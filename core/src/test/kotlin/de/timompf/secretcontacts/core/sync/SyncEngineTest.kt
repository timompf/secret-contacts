package de.timompf.secretcontacts.core.sync

import de.timompf.secretcontacts.core.FakeCardDavServer
import de.timompf.secretcontacts.core.dav.DavClient
import de.timompf.secretcontacts.core.dav.DavException
import de.timompf.secretcontacts.core.vcard
import okhttp3.mockwebserver.MockResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class InMemorySyncStore : SyncStore {
    val rows = LinkedHashMap<Long, StoredContact>()
    var token: String? = null
    private var nextId = 1L

    fun add(uid: String, vcard: String, state: SyncState, href: String? = null, etag: String? = null): Long {
        val id = nextId++
        rows[id] = StoredContact(id, 1, uid, href, etag, vcard, state)
        return id
    }

    fun edit(id: Long, vcard: String) { rows[id] = rows[id]!!.copy(vcard = vcard, state = SyncState.DIRTY) }
    fun markDeleted(id: Long) { rows[id] = rows[id]!!.copy(state = SyncState.DELETED) }
    fun byUid(uid: String) = rows.values.firstOrNull { it.uid == uid }

    override fun pending(bookId: Long) = rows.values.filter { it.state != SyncState.SYNCED }
    override fun byHref(bookId: Long) = rows.values.filter { it.href != null }.associateBy { it.href!! }
    override fun upsertFromServer(bookId: Long, href: String, etag: String, vcard: String) {
        val uid = Regex("UID:(.*)").find(vcard)!!.groupValues[1].trim()
        val existing = rows.values.firstOrNull { it.href == href }
        val id = existing?.id ?: nextId++
        rows[id] = StoredContact(id, bookId, uid, href, etag, vcard, SyncState.SYNCED)
    }
    var beforeMarkSynced: (() -> Unit)? = null
    override fun markSynced(id: Long, href: String, etag: String?, vcard: String): Boolean {
        beforeMarkSynced?.invoke()
        beforeMarkSynced = null
        val row = rows[id] ?: return false
        if (row.vcard != vcard || row.state == SyncState.DELETED) return false
        rows[id] = row.copy(href = href, etag = etag, state = SyncState.SYNCED)
        return true
    }
    override fun attachRemote(id: Long, href: String, etag: String?): Boolean {
        val row = rows[id] ?: return false
        rows[id] = row.copy(href = href, etag = etag, state = if (row.state == SyncState.NEW) SyncState.DIRTY else row.state)
        return true
    }
    override fun deleteLocal(id: Long) { rows.remove(id) }
    override fun setSyncToken(bookId: Long, token: String?) { this.token = token }
}

class SyncEngineTest {
    private val fake = FakeCardDavServer()
    private val store = InMemorySyncStore()
    private val engine = SyncEngine(DavClient(fake.baseUrl, "timon", "geheim"), store)
    private fun sync() = engine.syncBook(StoredBook(1, fake.bookUrl, store.token))

    @After
    fun tearDown() = fake.stop()

    @Test
    fun initialSyncDownloadsEverything() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        fake.putCard("b.vcf", vcard("b", "Bert", "B"))
        val report = sync()
        assertEquals(2, report.downloaded)
        assertEquals(2, store.rows.size)
        assertNotNull(store.token)
        assertTrue(store.rows.values.all { it.state == SyncState.SYNCED && it.etag != null })
    }

    @Test
    fun deltaAppliesChangeAndDeletion() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        fake.putCard("b.vcf", vcard("b", "Bert", "B"))
        sync()
        fake.putCard("a.vcf", vcard("a", "Anne", "A"))
        fake.removeCard("b.vcf")
        fake.requests.clear()
        val report = sync()
        assertEquals(1, report.downloaded)
        assertEquals(1, report.deleted)
        assertTrue(store.byUid("a")!!.vcard.contains("Anne"))
        assertNull(store.byUid("b"))
        assertTrue("Delta statt Volllauf", fake.requests.none { it.startsWith("PROPFIND") })
    }

    @Test
    fun secondSyncWithoutChangesDownloadsNothing() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        sync()
        assertEquals(SyncReport(), sync())
    }

    @Test
    fun uploadsNewEditedAndDeletedContacts() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        fake.putCard("b.vcf", vcard("b", "Bert", "B"))
        sync()
        store.add("neu-1", vcard("neu-1", "Neu", "N"), SyncState.NEW)
        store.edit(store.byUid("a")!!.id, vcard("a", "Anne", "A"))
        store.markDeleted(store.byUid("b")!!.id)
        val report = sync()
        assertEquals(3, report.uploaded)
        assertEquals(0, report.downloaded)
        assertTrue(report.conflicts.isEmpty())
        assertTrue(fake.cards[fake.bookPath + "neu-1.vcf"]!!.second.contains("FN:Neu N"))
        assertTrue(fake.cards[fake.bookPath + "a.vcf"]!!.second.contains("Anne"))
        assertNull(fake.cards[fake.bookPath + "b.vcf"])
        assertNull(store.byUid("b"))
        assertTrue(store.rows.values.all { it.state == SyncState.SYNCED })
        assertEquals(fake.cards[fake.bookPath + "neu-1.vcf"]!!.first, store.byUid("neu-1")!!.etag)
    }

    @Test
    fun serverWithoutEtagOnPutIsRefetched() {
        fake.returnEtagOnPut = false
        store.add("x", vcard("x", "Xaver", "X"), SyncState.NEW)
        sync()
        assertEquals(fake.cards[fake.bookPath + "x.vcf"]!!.first, store.byUid("x")!!.etag)
        assertEquals(1, store.rows.size)
    }

    @Test
    fun conflictServerWinsAndNameIsReported() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        sync()
        fake.putCard("a.vcf", vcard("a", "Server", "A"))
        store.edit(store.byUid("a")!!.id, vcard("a", "Lokal", "A"))
        val report = sync()
        assertEquals(listOf("Lokal A"), report.conflicts)
        assertTrue(store.byUid("a")!!.vcard.contains("Server"))
        assertEquals(SyncState.SYNCED, store.byUid("a")!!.state)
        assertTrue(fake.cards[fake.bookPath + "a.vcf"]!!.second.contains("Server"))
    }

    @Test
    fun remoteDeleteBeatsLocalEdit() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        sync()
        fake.removeCard("a.vcf")
        store.edit(store.byUid("a")!!.id, vcard("a", "Lokal", "A"))
        val report = sync()
        assertEquals(listOf("Lokal A"), report.conflicts)
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun localDeleteOfRemotelyChangedContactBringsItBack() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        sync()
        fake.putCard("a.vcf", vcard("a", "Server", "A"))
        store.markDeleted(store.byUid("a")!!.id)
        val report = sync()
        assertEquals(1, report.conflicts.size)
        assertEquals(SyncState.SYNCED, store.byUid("a")!!.state)
        assertTrue(store.byUid("a")!!.vcard.contains("Server"))
    }

    @Test
    fun contactRemovedDuringUploadDoesNotComeBack() {
        val id = store.add("neu", vcard("neu", "Neu", "N"), SyncState.NEW)
        store.beforeMarkSynced = { store.rows.remove(id) }
        sync()
        assertTrue(store.rows.isEmpty())
        assertNull(fake.cards[fake.bookPath + "neu.vcf"])
    }

    @Test
    fun contactEditedDuringUploadStaysPending() {
        val id = store.add("neu", vcard("neu", "Neu", "N"), SyncState.NEW)
        store.beforeMarkSynced = { store.rows[id] = store.rows[id]!!.copy(vcard = vcard("neu", "Später", "N")) }
        sync()
        assertEquals(SyncState.DIRTY, store.rows[id]!!.state)
        sync()
        assertEquals(SyncState.SYNCED, store.rows[id]!!.state)
        assertTrue(fake.cards[fake.bookPath + "neu.vcf"]!!.second.contains("Später"))
    }

    @Test
    fun invalidTokenFallsBackToFullComparison() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        fake.putCard("b.vcf", vcard("b", "Bert", "B"))
        sync()
        fake.putCard("c.vcf", vcard("c", "Cleo", "C"))
        fake.removeCard("b.vcf")
        fake.forgetTokens = true
        val report = sync()
        assertEquals(1, report.downloaded)
        assertEquals(1, report.deleted)
        assertEquals(setOf("a", "c"), store.rows.values.map { it.uid }.toSet())
    }

    @Test
    fun errorsLeaveLocalDataUntouched() {
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        sync()
        val id = store.byUid("a")!!.id
        store.edit(id, vcard("a", "Lokal", "A"))
        store.add("n", vcard("n", "Neu", "N"), SyncState.NEW)
        val before = store.rows.toMap()
        val tokenBefore = store.token
        for (response in listOf(
            MockResponse().setResponseCode(500),
            MockResponse().setResponseCode(401),
            MockResponse().setResponseCode(200).setBody("<html>Wartung</html>"),
        )) {
            fake.failAll = response
            try {
                sync()
                fail("Fehler erwartet")
            } catch (e: DavException) {
                // expected
            }
            assertEquals(before, store.rows.toMap())
            assertEquals(tokenBefore, store.token)
        }
    }
}
