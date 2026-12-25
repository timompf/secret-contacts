package de.timompf.secretcontacts.core.dav

import de.timompf.secretcontacts.core.FakeCardDavServer
import de.timompf.secretcontacts.core.vcard
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DavClientTest {
    private val fake = FakeCardDavServer()
    private fun client(password: String = "geheim", base: String = fake.baseUrl) = DavClient(base, "timon", password)

    @After
    fun tearDown() = fake.stop()

    private fun kindOf(block: () -> Unit): DavException.Kind {
        try {
            block()
        } catch (e: DavException) {
            return e.kind
        }
        fail("DavException erwartet")
        throw IllegalStateException()
    }

    @Test
    fun discoversOnlyAddressBooks() {
        val books = client().discoverBooks()
        assertEquals(listOf("Privat", "Versteckt"), books.map { it.displayName })
        assertEquals(fake.bookUrl, books[0].url)
        assertNotNull(books[0].syncToken)
    }

    @Test
    fun discoversFromServerRootViaWellKnownPaths() {
        val books = client(base = fake.url("/")).discoverBooks()
        assertEquals(2, books.size)
    }

    @Test
    fun discoversWhenBookUrlIsGivenDirectly() {
        assertEquals(listOf("Privat"), client(base = fake.bookUrl).discoverBooks().map { it.displayName })
    }

    @Test
    fun wrongPasswordIsUnauthorized() {
        assertEquals(DavException.Kind.UNAUTHORIZED, kindOf { client("falsch").discoverBooks() })
    }

    @Test
    fun htmlAnswerIsServerError() {
        fake.failAll = MockResponse().setResponseCode(207).setBody("<html><body>Login</body></html>")
        assertEquals(DavException.Kind.SERVER, kindOf { client().listEntries(fake.bookUrl) })
        fake.failAll = MockResponse().setResponseCode(200).setBody("<html><body>Login</body></html>")
        assertEquals(DavException.Kind.SERVER, kindOf { client().listEntries(fake.bookUrl) })
    }

    @Test
    fun unreachableServerIsNetworkError() {
        fake.stop()
        assertEquals(DavException.Kind.NETWORK, kindOf { client().listEntries(fake.bookUrl) })
    }

    @Test
    fun listMultigetPutDelete() {
        val c = client()
        val etag = c.put(fake.bookUrl + "a.vcf", vcard("a", "Anna", "Beispiel"), null)
        assertNotNull(etag)
        assertEquals("*", fake.server.takeRequests().last { it.method == "PUT" }.getHeader("If-None-Match"))
        val entries = c.listEntries(fake.bookUrl)
        assertEquals(listOf(fake.bookUrl + "a.vcf"), entries.map { it.href })
        val cards = c.multiget(fake.bookUrl, entries.map { it.href })
        assertTrue(cards.single().vcard.contains("FN:Anna Beispiel"))
        assertEquals(DavException.Kind.PRECONDITION_FAILED, kindOf { c.put(fake.bookUrl + "a.vcf", vcard("a", "X", "Y"), "\"alt\"") })
        assertEquals(DavException.Kind.PRECONDITION_FAILED, kindOf { c.put(fake.bookUrl + "a.vcf", vcard("a", "X", "Y"), null) })
        c.delete(fake.bookUrl + "a.vcf", etag!!)
        assertTrue(c.listEntries(fake.bookUrl).isEmpty())
        assertEquals(DavException.Kind.NOT_FOUND, kindOf { c.delete(fake.bookUrl + "a.vcf", etag) })
    }

    @Test
    fun syncDeltaReportsChangesAndDeletions() {
        val c = client()
        fake.putCard("a.vcf", vcard("a", "Anna", "A"))
        fake.putCard("b.vcf", vcard("b", "Bert", "B"))
        val token = c.currentSyncToken(fake.bookUrl)!!
        fake.putCard("a.vcf", vcard("a", "Anne", "A"))
        fake.removeCard("b.vcf")
        val delta = c.syncDelta(fake.bookUrl, token)
        assertEquals(listOf(fake.bookUrl + "a.vcf"), delta.changed.map { it.href })
        assertEquals(listOf(fake.bookUrl + "b.vcf"), delta.deletedHrefs)
        assertTrue(delta.newToken != token)
        fake.forgetTokens = true
        assertEquals(DavException.Kind.INVALID_SYNC_TOKEN, kindOf { c.syncDelta(fake.bookUrl, token) })
    }

    @Test
    fun multigetWorksInBatches() {
        repeat(120) { fake.putCard("c$it.vcf", vcard("c$it", "N$it", "F")) }
        val c = client()
        assertEquals(120, c.multiget(fake.bookUrl, c.listEntries(fake.bookUrl).map { it.href }).size)
    }

    @Test
    fun answersDigestChallenge() {
        val server = MockWebServer()
        val seen = ArrayList<String?>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val auth = request.getHeader("Authorization")
                seen += auth
                return if (auth == null || !auth.startsWith("Digest ")) {
                    MockResponse().setResponseCode(401)
                        .addHeader("WWW-Authenticate", "Digest realm=\"BaikalDAV\",qop=\"auth\",nonce=\"abc123\",opaque=\"op\"")
                } else {
                    MockResponse().setResponseCode(207).setBody("<d:multistatus xmlns:d=\"DAV:\"/>")
                }
            }
        }
        server.start()
        try {
            val c = DavClient(server.url("/dav.php/").toString(), "timon", "geheim")
            assertTrue(c.listEntries(server.url("/dav.php/x/").toString()).isEmpty())
            c.listEntries(server.url("/dav.php/x/").toString())
            val header = seen[1]!!
            assertTrue(header.contains("username=\"timon\""))
            assertTrue(header.contains("realm=\"BaikalDAV\""))
            assertTrue(header.contains("nonce=\"abc123\""))
            assertTrue(header.contains("uri=\"/dav.php/x/\""))
            assertTrue(header.contains("qop=auth"))
            assertTrue(Regex("response=\"[0-9a-f]{32}\"").containsMatchIn(header))
            // The second call is authenticated right away.
            assertEquals(3, seen.size)
            assertTrue(seen[2]!!.contains("nc=00000002"))
        } finally {
            server.shutdown()
        }
    }

    private fun MockWebServer.takeRequests(): List<RecordedRequest> {
        val list = ArrayList<RecordedRequest>()
        repeat(requestCount) { list += takeRequest() }
        return list
    }
}
