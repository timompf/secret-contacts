package de.timompf.secretcontacts.data

import de.timompf.secretcontacts.core.sync.StoredContact
import de.timompf.secretcontacts.core.sync.SyncState
import de.timompf.secretcontacts.core.sync.SyncStore
import de.timompf.secretcontacts.data.db.AppDatabase
import de.timompf.secretcontacts.data.db.ContactEntity

/** Connects the sync engine with the Room database. */
class RoomSyncStore(private val db: AppDatabase, private val indexer: ContactIndexer) : SyncStore {

    override fun pending(bookId: Long): List<StoredContact> = db.contacts().pending(bookId).map(::toStored)

    override fun byHref(bookId: Long): Map<String, StoredContact> =
        db.contacts().withHref(bookId).associate { it.href!! to toStored(it) }

    override fun upsertFromServer(bookId: Long, href: String, etag: String, vcard: String) {
        db.runInTransaction {
            val existing = db.contacts().byHref(bookId, href)
            val base = existing ?: ContactEntity(bookId = bookId, uid = "", vcard = vcard, state = "SYNCED", displayName = "", sortKey = "")
            indexer.store(base.copy(href = href, etag = etag, vcard = vcard, state = SyncState.SYNCED.name))
        }
    }

    override fun markSynced(id: Long, href: String, etag: String?, vcard: String): Boolean =
        db.contacts().markSynced(id, href, etag, vcard) > 0

    override fun attachRemote(id: Long, href: String, etag: String?): Boolean = db.contacts().attachRemote(id, href, etag) > 0

    override fun deleteLocal(id: Long) = db.contacts().delete(id)

    override fun setSyncToken(bookId: Long, token: String?) = db.books().setSyncToken(bookId, token)

    private fun toStored(e: ContactEntity) = StoredContact(
        id = e.id,
        bookId = e.bookId,
        uid = e.uid,
        href = e.href,
        etag = e.etag,
        vcard = e.vcard,
        state = runCatching { SyncState.valueOf(e.state) }.getOrDefault(SyncState.SYNCED),
    )
}
