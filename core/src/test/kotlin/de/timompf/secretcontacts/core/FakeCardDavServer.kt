package de.timompf.secretcontacts.core

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest

/** A tiny in-memory CardDAV server with one user and one address book at /dav.php/addressbooks/timon/default/. */
class FakeCardDavServer : Dispatcher() {
    val server = MockWebServer()
    val bookPath = "/dav.php/addressbooks/timon/default/"
    val cards = LinkedHashMap<String, Pair<String, String>>() // path -> (etag, vcard)
    private val history = ArrayList<Pair<String, Boolean>>() // path, deleted
    var requireAuth = true
    var returnEtagOnPut = true
    var failAll: MockResponse? = null
    var forgetTokens = false
    val requests = ArrayList<String>()
    private var etagCounter = 0

    init {
        server.dispatcher = this
        server.start()
    }

    val baseUrl: String get() = server.url("/dav.php/").toString()
    val bookUrl: String get() = server.url(bookPath).toString()
    fun url(path: String) = server.url(path).toString()
    fun stop() { server.shutdown() }

    fun putCard(name: String, vcard: String): String {
        val path = bookPath + name
        val etag = "\"e${++etagCounter}\""
        cards[path] = etag to vcard
        history += path to false
        return etag
    }

    fun removeCard(name: String) {
        val path = bookPath + name
        cards.remove(path)
        history += path to true
    }

    private fun token() = "http://sabre.io/ns/sync/${history.size}"

    override fun dispatch(request: RecordedRequest): MockResponse {
        val path = request.requestUrl!!.encodedPath
        requests += "${request.method} $path"
        failAll?.let { return it }
        if (requireAuth && request.getHeader("Authorization") != "Basic dGltb246Z2VoZWlt") {
            return MockResponse().setResponseCode(401).addHeader("WWW-Authenticate", "Basic realm=\"BaikalDAV\"")
        }
        val body = request.body.readUtf8()
        return when (request.method) {
            "PROPFIND" -> propfind(path, request.getHeader("Depth") ?: "0")
            "REPORT" -> if (body.contains("sync-collection")) syncCollection(body) else multiget(body)
            "PUT" -> put(path, body, request)
            "DELETE" -> delete(path, request)
            else -> MockResponse().setResponseCode(405)
        }
    }

    private fun ms(inner: String, extra: String = "") = MockResponse().setResponseCode(207)
        .addHeader("Content-Type", "application/xml; charset=utf-8")
        .setBody("""<?xml version="1.0"?><d:multistatus xmlns:d="DAV:" xmlns:card="urn:ietf:params:xml:ns:carddav" xmlns:cs="http://calendarserver.org/ns/">$inner$extra</d:multistatus>""")

    private fun resp(href: String, props: String) =
        "<d:response><d:href>$href</d:href><d:propstat><d:prop>$props</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat></d:response>"

    private fun bookProps(name: String) =
        "<d:resourcetype><d:collection/><card:addressbook/></d:resourcetype><d:displayname>$name</d:displayname><cs:getctag>c${history.size}</cs:getctag><d:sync-token>${token()}</d:sync-token>"

    private fun propfind(path: String, depth: String): MockResponse = when (path) {
        "/dav.php/" -> ms(resp(path, "<d:current-user-principal><d:href>/dav.php/principals/timon/</d:href></d:current-user-principal><d:resourcetype><d:collection/></d:resourcetype>"))
        "/dav.php/principals/timon/" -> ms(resp(path, "<card:addressbook-home-set><d:href>/dav.php/addressbooks/timon/</d:href></card:addressbook-home-set>"))
        "/dav.php/addressbooks/timon/" -> ms(
            resp(path, "<d:resourcetype><d:collection/></d:resourcetype>") +
                resp(bookPath, bookProps("Privat")) +
                resp("/dav.php/addressbooks/timon/hidden/", bookProps("Versteckt")) +
                resp("/dav.php/addressbooks/timon/notes/", "<d:resourcetype><d:collection/></d:resourcetype><d:displayname>Kein Adressbuch</d:displayname>"),
        )
        bookPath -> {
            val self = resp(path, bookProps("Privat"))
            if (depth == "0") ms(self)
            else ms(self + cards.entries.joinToString("") { (p, v) -> resp(p, "<d:getetag>${v.first}</d:getetag><d:resourcetype/>") })
        }
        else -> MockResponse().setResponseCode(404)
    }

    private fun syncCollection(body: String): MockResponse {
        val sent = Regex("<d:sync-token>([^<]*)</d:sync-token>").find(body)?.groupValues?.get(1).orEmpty()
        val index = sent.substringAfterLast('/').toIntOrNull()
        if (forgetTokens || index == null || index > history.size) {
            return MockResponse().setResponseCode(403)
                .setBody("""<?xml version="1.0"?><d:error xmlns:d="DAV:"><d:valid-sync-token/></d:error>""")
        }
        val touched = history.drop(index).map { it.first }.distinct()
        val inner = touched.joinToString("") { p ->
            val card = cards[p]
            if (card == null) "<d:response><d:href>$p</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>"
            else resp(p, "<d:getetag>${card.first}</d:getetag>")
        }
        return ms(inner, "<d:sync-token>${token()}</d:sync-token>")
    }

    private fun multiget(body: String): MockResponse {
        val hrefs = Regex("<d:href>([^<]*)</d:href>").findAll(body).map { it.groupValues[1] }.toList()
        val inner = hrefs.joinToString("") { p ->
            val card = cards[p]
            if (card == null) "<d:response><d:href>$p</d:href><d:status>HTTP/1.1 404 Not Found</d:status></d:response>"
            else resp(p, "<d:getetag>${card.first}</d:getetag><card:address-data>${card.second.replace("&", "&amp;").replace("<", "&lt;")}</card:address-data>")
        }
        return ms(inner)
    }

    private fun put(path: String, body: String, request: RecordedRequest): MockResponse {
        val existing = cards[path]
        val ifMatch = request.getHeader("If-Match")
        val ifNoneMatch = request.getHeader("If-None-Match")
        if (ifNoneMatch == "*" && existing != null) return MockResponse().setResponseCode(412)
        if (ifMatch != null && existing == null) return MockResponse().setResponseCode(404)
        if (ifMatch != null && ifMatch != "*" && existing!!.first != ifMatch) return MockResponse().setResponseCode(412)
        val etag = putCard(path.removePrefix(bookPath), body)
        return MockResponse().setResponseCode(if (existing == null) 201 else 204).apply { if (returnEtagOnPut) addHeader("ETag", etag) }
    }

    private fun delete(path: String, request: RecordedRequest): MockResponse {
        val existing = cards[path] ?: return MockResponse().setResponseCode(404)
        val ifMatch = request.getHeader("If-Match")
        if (ifMatch != null && ifMatch != "*" && existing.first != ifMatch) return MockResponse().setResponseCode(412)
        removeCard(path.removePrefix(bookPath))
        return MockResponse().setResponseCode(204)
    }
}

fun vcard(uid: String, given: String, family: String, phone: String = "0171 1111111") =
    "BEGIN:VCARD\r\nVERSION:3.0\r\nUID:$uid\r\nN:$family;$given;;;\r\nFN:$given $family\r\nTEL;TYPE=CELL:$phone\r\nEND:VCARD\r\n"
