package de.timompf.secretcontacts.data

import de.timompf.secretcontacts.core.dav.DavClient
import de.timompf.secretcontacts.core.dav.DavException
import de.timompf.secretcontacts.core.dav.RemoteBook
import de.timompf.secretcontacts.core.duplicates.ContactMerger
import de.timompf.secretcontacts.core.duplicates.DuplicateFinder
import de.timompf.secretcontacts.core.duplicates.DuplicateGroup
import de.timompf.secretcontacts.core.duplicates.DuplicateKeys
import de.timompf.secretcontacts.core.duplicates.DuplicateReason
import de.timompf.secretcontacts.core.importer.ImportPlan
import de.timompf.secretcontacts.core.importer.VcfImporter
import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.core.sync.StoredBook
import de.timompf.secretcontacts.core.sync.SyncEngine
import de.timompf.secretcontacts.core.sync.SyncState
import de.timompf.secretcontacts.core.vcard.ParsedCard
import de.timompf.secretcontacts.core.vcard.VCardMapper
import de.timompf.secretcontacts.data.db.AppDatabase
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.data.db.ContactEntity
import de.timompf.secretcontacts.data.db.ContactRow
import de.timompf.secretcontacts.data.db.ContactVersion
import de.timompf.secretcontacts.data.db.NumberOwner
import de.timompf.secretcontacts.data.db.NumberSimEntity
import de.timompf.secretcontacts.mirror.ContactsMirror
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class SyncStatus(val running: Boolean = false, val message: String? = null, val failed: Boolean = false)

data class SyncSummary(val uploaded: Int, val downloaded: Int, val deleted: Int, val conflicts: List<String>, val error: String?)

/** [numberSims] holds the SIM of single numbers by their [ContactRepository.matchKey]. */
data class LoadedContact(val entity: ContactEntity, val data: ContactData, val numberSims: Map<String, String>)

/** Single entry point for everything that reads or changes contacts. */
class ContactRepository(
    private val db: AppDatabase,
    private val credentials: Credentials,
    private val prefs: Prefs,
    private val mirror: ContactsMirror,
    scope: CoroutineScope,
    private val onLocalChange: () -> Unit,
) {
    private val http = OkHttpClient()
    private val indexer = ContactIndexer(db) { prefs.region() }
    private val syncMutex = Mutex()
    private val _status = MutableStateFlow(SyncStatus())

    val status: StateFlow<SyncStatus> = _status
    val books: Flow<List<BookEntity>> = db.books().observeAll()
    val rows: Flow<List<ContactRow>> = db.contacts().observeRows()
    val owners: Flow<List<NumberOwner>> = db.contacts().observeOwners()
    val pendingCount: Flow<Int> = db.contacts().observePendingCount()

    fun account(): Account? = credentials.load()

    fun observeContact(id: Long): Flow<ContactEntity?> = db.contacts().observe(id)

    // --- Account and books -------------------------------------------------------------------

    /** Checks the login and returns the address books found on the server. */
    suspend fun discover(url: String, username: String, password: String): List<RemoteBook> = withContext(Dispatchers.IO) {
        DavClient(url, username, password, http).discoverBooks()
    }

    suspend fun discoverWithSavedAccount(): List<RemoteBook> {
        val account = credentials.load() ?: throw DavException(DavException.Kind.UNAUTHORIZED, "Kein Konto eingerichtet.")
        return discover(account.url, account.username, account.password)
    }

    /**
     * Saves the login and syncs the [selected] books. A book is removed from the device only when the
     * server listed it in [discovered] and the user unticked it, never because the server was unreachable.
     */
    suspend fun applyBookSelection(account: Account, discovered: List<RemoteBook>, selected: List<RemoteBook>) = withContext(Dispatchers.IO) {
        credentials.save(account)
        val existing = db.books().all()
        val wanted = selected.map { it.url }.toSet()
        val offered = discovered.map { it.url }.toSet()
        for (book in existing) if (book.url in offered && book.url !in wanted) db.books().delete(book.id)
        val known = existing.map { it.url }.toSet()
        var color = existing.size
        for (remote in selected) {
            if (remote.url in known) continue
            db.books().insert(BookEntity(url = remote.url, name = remote.displayName, color = color++ % 8))
        }
        prefs.setupDone = true
        reconcileMirror()
    }

    /** Removes the server login and its books. Local books stay. Returns true when books remain on the device. */
    suspend fun logout(): Boolean = withContext(Dispatchers.IO) {
        db.books().deleteServerBooks()
        credentials.clear()
        reconcileMirror()
        val remaining = db.books().count() > 0
        if (!remaining) prefs.setupDone = false
        remaining
    }

    val hasSetup: Boolean get() = prefs.setupDone || account() != null

    // --- Local books (without a server) ------------------------------------------------------

    /** Starts the app without a server: one local book, unless books already exist. */
    suspend fun startLocal(defaultName: String) = withContext(Dispatchers.IO) {
        if (db.books().count() == 0) createLocalBookBlocking(defaultName)
        prefs.setupDone = true
    }

    suspend fun createLocalBook(name: String): Long = withContext(Dispatchers.IO) { createLocalBookBlocking(name) }

    private fun createLocalBookBlocking(name: String): Long =
        db.books().insert(BookEntity(url = BookEntity.LOCAL_PREFIX + UUID.randomUUID(), name = name.trim(), color = db.books().count() % 8))

    suspend fun renameBook(bookId: Long, name: String) = withContext(Dispatchers.IO) { db.books().rename(bookId, name.trim()) }

    /** Deletes a local book with all its contacts. Server books are removed through the book selection instead. */
    suspend fun deleteLocalBook(bookId: Long) = withContext(Dispatchers.IO) {
        val book = db.books().get(bookId) ?: return@withContext
        if (!book.isLocal) return@withContext
        db.books().delete(bookId)
        reconcileMirror()
    }

    /** All contacts of a book as one `.vcf` text, as a backup or to move elsewhere. */
    suspend fun exportBook(bookId: Long): String = withContext(Dispatchers.IO) {
        db.contacts().allOfBook(bookId).joinToString("") { it.vcard.trimEnd() + "\r\n" }
    }

    /** Sets or clears the per-contact override of „visible to other apps“. */
    suspend fun setContactVisibility(contactId: Long, visibility: String?) {
        val loaded = load(contactId) ?: return
        save(loaded.entity.bookId, loaded.data.copy(visibility = visibility), contactId)
    }

    /**
     * Refreshes all derived columns after an update of the app. Every contact is read right before it is written, so
     * that a change by the user or a sync running at the same time is not undone.
     */
    suspend fun reindexAll() = withContext(Dispatchers.IO) {
        for (id in db.contacts().ids()) db.runInTransaction { db.contacts().get(id)?.let { indexer.store(it) } }
        reconcileMirror()
    }

    suspend fun setVisible(bookId: Long, visible: Boolean) = withContext(Dispatchers.IO) {
        db.books().setVisible(bookId, visible)
        reconcileMirror()
    }

    suspend fun setBookSim(bookId: Long, sim: String?) = withContext(Dispatchers.IO) { db.books().setDefaultSim(bookId, sim) }

    suspend fun setBookColor(bookId: Long, color: Int) = withContext(Dispatchers.IO) { db.books().setColor(bookId, color) }

    suspend fun setContactSim(contactId: Long, sim: String?) = withContext(Dispatchers.IO) { db.contacts().setSim(contactId, sim) }

    fun observeNumberSims(contactId: Long): Flow<Map<String, String>> = db.contacts().observeNumberSims(contactId).map(::simsByKey)

    /** Sets the SIM for one number of a contact, or with null goes back to the one of the contact. */
    suspend fun setNumberSim(contactId: Long, number: String, sim: String?) = withContext(Dispatchers.IO) {
        val key = matchKey(number)
        if (sim == null) db.contacts().clearNumberSim(contactId, key) else db.contacts().setNumberSim(NumberSimEntity(contactId, key, sim))
    }

    private fun simsByKey(entries: List<NumberSimEntity>): Map<String, String> = entries.associate { it.matchKey to it.sim }

    // --- Contacts ----------------------------------------------------------------------------

    suspend fun load(id: Long): LoadedContact? = withContext(Dispatchers.IO) {
        val entity = db.contacts().get(id) ?: return@withContext null
        val data = runCatching { VCardMapper.parse(entity.vcard) }.getOrNull() ?: return@withContext null
        LoadedContact(entity, data, simsByKey(db.contacts().numberSims(id)))
    }

    fun parse(entity: ContactEntity): ContactData? = runCatching { VCardMapper.parse(entity.vcard) }.getOrNull()

    /** Creates a contact in [bookId] or changes [existingId]. Returns the row id. */
    suspend fun save(bookId: Long, data: ContactData, existingId: Long?): Long = withContext(Dispatchers.IO) {
        val existing = existingId?.let { db.contacts().get(it) }
        val id = if (existing != null) {
            change(existing, data)
        } else {
            val withUid = data.copy(uid = UUID.randomUUID().toString())
            val vcard = VCardMapper.write(withUid, null)
            indexer.store(
                ContactEntity(bookId = bookId, uid = withUid.uid, vcard = vcard, state = SyncState.NEW.name, displayName = "", sortKey = ""),
                withUid,
            )
        }
        afterLocalChange()
        id
    }

    /** Writes [data] into [existing] and marks it for the next upload. */
    private fun change(existing: ContactEntity, data: ContactData): Long {
        val vcard = VCardMapper.write(data.copy(uid = existing.uid), existing.vcard)
        val state = if (existing.href == null) SyncState.NEW else SyncState.DIRTY
        return indexer.store(existing.copy(vcard = vcard, state = state.name))
    }

    suspend fun setFavorite(ids: Collection<Long>, favorite: Boolean) = withContext(Dispatchers.IO) {
        db.runInTransaction {
            for (id in ids) {
                val entity = db.contacts().get(id) ?: continue
                val data = parse(entity) ?: continue
                if (data.favorite != favorite) change(entity, data.copy(favorite = favorite))
            }
        }
        afterLocalChange()
    }

    suspend fun delete(ids: Collection<Long>) = withContext(Dispatchers.IO) {
        db.runInTransaction { ids.forEach(::deleteRow) }
        afterLocalChange()
    }

    /** Moves contacts to another book: created there, deleted in the old one. */
    suspend fun move(ids: Collection<Long>, targetBookId: Long) = withContext(Dispatchers.IO) {
        db.runInTransaction {
            for (id in ids) {
                val entity = db.contacts().get(id) ?: continue
                if (entity.bookId == targetBookId) continue
                val moved = indexer.store(entity.copy(id = 0, bookId = targetBookId, href = null, etag = null, state = SyncState.NEW.name))
                db.contacts().copyNumberSims(from = id, to = moved)
                deleteRow(id)
            }
        }
        afterLocalChange()
    }

    private fun deleteRow(id: Long) {
        val entity = db.contacts().get(id) ?: return
        if (entity.href == null) db.contacts().delete(id) else db.contacts().markDeleted(id)
    }

    private fun afterLocalChange() {
        db.contacts().settleLocalBooks()
        reconcileMirror()
        onLocalChange()
    }

    /** A failing contact store must not undo or block a change that is already saved; the next run repairs the copy. */
    private fun reconcileMirror() {
        runCatching { mirror.reconcile() }
    }

    /** Finds the contact a phone number belongs to. Blocking, call from a background thread. */
    fun ownerOf(number: String): NumberOwner? {
        val key = PhoneNumbers.matchKey(number, prefs.region())
        if (key.isEmpty()) return null
        return db.contacts().ownerOf(key)
    }

    fun book(id: Long): BookEntity? = db.books().get(id)

    fun matchKey(number: String): String = PhoneNumbers.matchKey(number, prefs.region())

    // --- Duplicates --------------------------------------------------------------------------

    private val dismissedDuplicates = MutableStateFlow(prefs.dismissedDuplicates)
    /** Reading all vCards takes a while, so only contacts that changed are read again. */
    private val duplicateKeys = ConcurrentHashMap<Long, Pair<String, DuplicateKeys?>>()

    val hasDismissedDuplicates: Flow<Boolean> = dismissedDuplicates.map { it.isNotEmpty() }

    /** Contacts that may exist more than once, in all books. Compared once for all views, and only while one of them is open. */
    val duplicates: Flow<List<DuplicateGroup>> = combine(db.contacts().observeVersions().distinctUntilChanged(), dismissedDuplicates) { versions, dismissed ->
        DuplicateFinder.groups(keysOf(versions), dismissed)
    }.distinctUntilChanged().flowOn(Dispatchers.IO)
        .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0), replay = 1)

    private fun keysOf(versions: List<ContactVersion>): List<DuplicateKeys> {
        val region = prefs.region()
        duplicateKeys.keys.retainAll(versions.mapTo(HashSet()) { it.id })
        return versions.mapNotNull { (id, hash) ->
            // Numbers are read differently in another country.
            val version = "$region:$hash"
            val cached = duplicateKeys[id]?.takeIf { it.first == version }
                ?: (version to db.contacts().get(id)?.let(::parse)?.let { DuplicateFinder.keys(id, it, region) }).also { duplicateKeys[id] = it }
            cached.second
        }
    }

    /** The contacts of the group [contactId] is in, or an empty list. */
    suspend fun duplicateGroup(contactId: Long): List<LoadedContact> = withContext(Dispatchers.IO) {
        DuplicateFinder.groups(keysOf(db.contacts().versions()), dismissedDuplicates.value)
            .firstOrNull { contactId in it.ids }?.ids.orEmpty().mapNotNull { load(it) }
    }

    /** Contacts that may be the same as [data], which is not saved yet. */
    suspend fun duplicatesOf(data: ContactData): List<LoadedContact> = withContext(Dispatchers.IO) {
        val candidate = DuplicateFinder.keys(0, data, prefs.region())
        DuplicateFinder.matches(candidate, keysOf(db.contacts().versions())).mapNotNull { load(it.id) }
    }

    /** How many of [cards] resemble a contact that is already in any of the books. */
    suspend fun similarCount(cards: List<ParsedCard>): Int = withContext(Dispatchers.IO) {
        val region = prefs.region()
        val new = cards.mapIndexed { i, card -> DuplicateFinder.keys(-1L - i, card.data, region) }
        DuplicateFinder.groups(keysOf(db.contacts().versions()) + new, emptySet())
            .filter { group -> (group.certain || DuplicateReason.NAME in group.reasons) && group.ids.any { it > 0 } }
            .sumOf { group -> group.ids.count { it < 0 } }
    }

    /** Result of merging [contacts]. The first one is kept: it names the book, and its values win. */
    fun mergedData(contacts: List<LoadedContact>, nameFrom: Int, bookVisible: (Long) -> Boolean): ContactData =
        ContactMerger.merge(contacts.map { it.data }, nameFrom, prefs.region())
            .copy(visibility = Visibility.merged(contacts.map { it.data.visibility to bookVisible(it.entity.bookId) }))

    /**
     * Replaces [contacts] by one new contact in the book of the first one and returns its id. Returns null and changes
     * nothing when one of them is no longer what the user has seen.
     *
     * The result is a new contact on purpose. If the kept one were changed instead, a newer version on the server would
     * win at the next sync, while the others with their numbers would already be deleted.
     */
    suspend fun mergeContacts(contacts: List<LoadedContact>, nameFrom: Int): Long? = withContext(Dispatchers.IO) {
        var merged: Long? = null
        db.runInTransaction {
            val unchanged = contacts.all { (seen) ->
                val now = db.contacts().get(seen.id)
                now != null && now.state != SyncState.DELETED.name && now.contentHash == seen.contentHash && now.bookId == seen.bookId
            }
            if (!unchanged) return@runInTransaction
            val data = mergedData(contacts, nameFrom) { db.books().get(it)?.visibleToOtherApps == true }.copy(uid = UUID.randomUUID().toString())
            val kept = contacts.first().entity
            val current = contacts.map { it to (db.contacts().get(it.entity.id)?.sim) }
            val sim = current.firstNotNullOfOrNull { it.second }
            val id = indexer.store(
                kept.copy(
                    id = 0, uid = data.uid, href = null, etag = null, state = SyncState.NEW.name, sim = sim,
                    vcard = VCardMapper.merge(data, kept.vcard, contacts.drop(1).map { it.entity.vcard }),
                ),
            )
            val sims = LinkedHashMap<String, String>()
            val seenNumbers = HashSet<String>()
            for ((contact, contactSim) in current) {
                val own = simsByKey(db.contacts().numberSims(contact.entity.id))
                for (key in contact.data.phones.map { matchKey(it.value) }) {
                    // A number that was called with another SIM than the merged contact keeps it.
                    val numberSim = own[key] ?: contactSim?.takeIf { it != sim && key !in seenNumbers }
                    if (numberSim != null) sims.putIfAbsent(key, numberSim)
                    seenNumbers += key
                }
            }
            for ((key, numberSim) in sims) db.contacts().setNumberSim(NumberSimEntity(id, key, numberSim))
            contacts.forEach { deleteRow(it.entity.id) }
            merged = id
        }
        if (merged != null) afterLocalChange()
        merged
    }

    /** Remembers that the contacts with these [uids] are different people. */
    fun dismissDuplicates(uids: List<String>) {
        val pairs = uids.flatMapIndexed { i, a -> uids.drop(i + 1).map { b -> DuplicateFinder.pairKey(a, b) } }
        dismissedDuplicates.update { it + pairs }
        prefs.dismissedDuplicates = dismissedDuplicates.value
    }

    fun restoreDismissedDuplicates() {
        dismissedDuplicates.value = emptySet()
        prefs.dismissedDuplicates = emptySet()
    }

    // --- Import ------------------------------------------------------------------------------

    suspend fun planImport(bookId: Long, vcf: String): ImportPlan = withContext(Dispatchers.IO) {
        val existing = db.contacts().allOfBook(bookId).mapNotNull(::parse)
        VcfImporter.plan(vcf, existing, prefs.region())
    }

    suspend fun applyImport(bookId: Long, plan: ImportPlan) = withContext(Dispatchers.IO) {
        db.runInTransaction {
            for (card in plan.toCreate) {
                indexer.store(
                    ContactEntity(bookId = bookId, uid = card.data.uid, vcard = card.vcard, state = SyncState.NEW.name, displayName = "", sortKey = ""),
                    card.data,
                )
            }
        }
        afterLocalChange()
    }

    // --- Sync --------------------------------------------------------------------------------

    /** Syncs all books one after another. Never throws; errors end up in the summary and on the book. */
    suspend fun syncAll(): SyncSummary = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val account = credentials.load()
                ?: return@withLock SyncSummary(0, 0, 0, emptyList(), "Kein Konto eingerichtet.")
            _status.value = SyncStatus(running = true)
            val dav = DavClient(account.url, account.username, account.password, http)
            val engine = SyncEngine(dav, RoomSyncStore(db, indexer))
            var up = 0
            var down = 0
            var gone = 0
            val conflicts = ArrayList<String>()
            var error: String? = null
            for (book in db.books().all()) {
                if (book.isLocal) continue
                try {
                    val report = engine.syncBook(StoredBook(book.id, book.url, book.syncToken))
                    up += report.uploaded
                    down += report.downloaded
                    gone += report.deleted
                    conflicts += report.conflicts
                    db.books().setSyncResult(book.id, System.currentTimeMillis(), null)
                } catch (e: DavException) {
                    error = e.message
                    db.books().setSyncResult(book.id, book.lastSync, e.message)
                    // Without network or with a wrong password the other books will fail the same way.
                    if (e.kind == DavException.Kind.NETWORK || e.kind == DavException.Kind.UNAUTHORIZED) break
                } catch (e: Exception) {
                    error = "Unerwarteter Fehler: ${e.message}"
                    db.books().setSyncResult(book.id, book.lastSync, error)
                }
            }
            runCatching { mirror.reconcile() }
            if (conflicts.isNotEmpty()) prefs.lastConflicts = conflicts.joinToString(", ")
            _status.value = SyncStatus(running = false, message = error, failed = error != null)
            SyncSummary(up, down, gone, conflicts, error)
        }
    }
}
