package de.timompf.secretcontacts.core.dav

import de.timompf.secretcontacts.core.dav.DavXml.child
import de.timompf.secretcontacts.core.dav.DavXml.children
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

data class RemoteBook(val url: String, val displayName: String, val ctag: String?, val syncToken: String?)

data class RemoteEntry(val href: String, val etag: String)

data class RemoteCard(val href: String, val etag: String, val vcard: String)

data class SyncDelta(val changed: List<RemoteEntry>, val deletedHrefs: List<String>, val newToken: String?)

/** Minimal CardDAV client. All hrefs it returns are absolute URLs. */
class DavClient(
    baseUrl: String,
    username: String,
    password: String,
    http: OkHttpClient = OkHttpClient(),
) {
    private val base: HttpUrl = normalizeBase(baseUrl)
    private val http: OkHttpClient

    init {
        val auth = DavAuth(username, password)
        this.http = http.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .authenticator(auth)
            .addInterceptor(auth)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /** Finds all address books of the user, starting from the configured URL. */
    fun discoverBooks(): List<RemoteBook> {
        val origin = base.newBuilder().encodedPath("/").query(null).build()
        val candidates = listOfNotNull(
            base,
            origin.resolve("/.well-known/carddav"),
            origin.resolve("/dav.php/"),
            origin.resolve("/baikal/dav.php/"),
        ).distinct()
        var firstError: DavException? = null
        for (candidate in candidates) {
            try {
                val books = discoverFrom(candidate)
                if (books.isNotEmpty()) return books
            } catch (e: DavException) {
                // Wrong credentials or no network will not get better with another path.
                if (e.kind == DavException.Kind.UNAUTHORIZED || e.kind == DavException.Kind.NETWORK) throw e
                if (firstError == null) firstError = e
            }
        }
        throw firstError ?: DavException(DavException.Kind.NOT_FOUND, "Unter dieser Adresse wurden keine Adressbücher gefunden.")
    }

    private fun discoverFrom(start: HttpUrl): List<RemoteBook> {
        val (url, ms) = propfind(
            start, 0,
            "<d:current-user-principal/><d:resourcetype/><d:displayname/><card:addressbook-home-set/><cs:getctag/><d:sync-token/>",
        )
        val self = ms.responses.firstOrNull() ?: return emptyList()
        if (isAddressBook(self)) return listOf(toBook(url, self))

        var homes = hrefs(self, NS_CARD, "addressbook-home-set", url)
        if (homes.isEmpty()) {
            val principal = hrefs(self, NS_DAV, "current-user-principal", url).firstOrNull()
            if (principal != null) {
                val (principalUrl, pms) = propfind(principal, 0, "<card:addressbook-home-set/>")
                homes = pms.responses.firstOrNull()?.let { hrefs(it, NS_CARD, "addressbook-home-set", principalUrl) }.orEmpty()
            }
        }
        // The given URL may itself be the folder that holds the address books.
        if (homes.isEmpty()) homes = listOf(url)

        val books = ArrayList<RemoteBook>()
        for (home in homes.distinct()) {
            val (homeUrl, hms) = propfind(home, 1, "<d:resourcetype/><d:displayname/><cs:getctag/><d:sync-token/>")
            for (r in hms.responses) {
                if (!isAddressBook(r)) continue
                val bookUrl = homeUrl.resolve(r.href) ?: continue
                books += toBook(bookUrl, r)
            }
        }
        return books.distinctBy { it.url }
    }

    fun listEntries(bookUrl: String): List<RemoteEntry> {
        val (url, ms) = propfind(parse(bookUrl), 1, "<d:getetag/><d:resourcetype/>")
        return ms.responses.mapNotNull { r ->
            val etag = r.props["{$NS_DAV}getetag"]?.textContent?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (r.props["{$NS_DAV}resourcetype"]?.child(NS_DAV, "collection") != null) return@mapNotNull null
            val href = url.resolve(r.href)?.toString() ?: return@mapNotNull null
            RemoteEntry(href, etag)
        }
    }

    fun currentSyncToken(bookUrl: String): String? {
        val (_, ms) = propfind(parse(bookUrl), 0, "<d:sync-token/>")
        return ms.responses.firstOrNull()?.props?.get("{$NS_DAV}sync-token")?.textContent?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Changes since [token]. Throws [DavException.Kind.INVALID_SYNC_TOKEN] when the server no longer knows it. */
    fun syncDelta(bookUrl: String, token: String): SyncDelta {
        val url = parse(bookUrl)
        val body = """<?xml version="1.0" encoding="utf-8"?>
<d:sync-collection xmlns:d="DAV:">
  <d:sync-token>${DavXml.escape(token)}</d:sync-token>
  <d:sync-level>1</d:sync-level>
  <d:prop><d:getetag/></d:prop>
</d:sync-collection>"""
        val (finalUrl, text) = execute("REPORT", url, body, mapOf("Depth" to "1"), syncReport = true)
        val ms = DavXml.parse(text)
        val changed = ArrayList<RemoteEntry>()
        val deleted = ArrayList<String>()
        for (r in ms.responses) {
            val href = finalUrl.resolve(r.href) ?: continue
            if (href.toString().trimEnd('/') == finalUrl.toString().trimEnd('/')) continue
            val etag = r.props["{$NS_DAV}getetag"]?.textContent?.trim()?.takeIf { it.isNotEmpty() }
            when {
                r.status == 404 -> deleted += href.toString()
                etag != null -> changed += RemoteEntry(href.toString(), etag)
            }
        }
        return SyncDelta(changed, deleted, ms.syncToken)
    }

    fun multiget(bookUrl: String, hrefs: List<String>): List<RemoteCard> {
        val url = parse(bookUrl)
        val result = ArrayList<RemoteCard>()
        for (batch in hrefs.chunked(50)) {
            val body = buildString {
                append("""<?xml version="1.0" encoding="utf-8"?>""")
                append("""<card:addressbook-multiget xmlns:d="DAV:" xmlns:card="urn:ietf:params:xml:ns:carddav">""")
                append("<d:prop><d:getetag/><card:address-data/></d:prop>")
                for (h in batch) append("<d:href>").append(DavXml.escape(parse(h).encodedPath)).append("</d:href>")
                append("</card:addressbook-multiget>")
            }
            val (finalUrl, text) = execute("REPORT", url, body, mapOf("Depth" to "1"))
            for (r in DavXml.parse(text).responses) {
                val etag = r.props["{$NS_DAV}getetag"]?.textContent?.trim() ?: continue
                val data = r.props["{$NS_CARD}address-data"]?.textContent?.takeIf { it.isNotBlank() } ?: continue
                val href = finalUrl.resolve(r.href) ?: continue
                result += RemoteCard(href.toString(), etag, data)
            }
        }
        return result
    }

    /**
     * Stores a vCard. [ifMatch] is the ETag the change is based on, null for a new contact.
     * Returns the new ETag when the server sends one.
     */
    fun put(url: String, vcard: String, ifMatch: String?): String? {
        val request = Request.Builder().url(parse(url))
            .put(vcard.toRequestBody(VCARD))
            .apply { if (ifMatch != null) header("If-Match", ifMatch) else header("If-None-Match", "*") }
            .build()
        return call(request) { response ->
            val etag = response.header("ETag")?.takeIf { it.isNotBlank() }
            // A plain 200 without ETag is what login pages and captive portals answer, not a CardDAV server.
            if (response.code !in listOf(201, 204) && etag == null) {
                throw DavException(DavException.Kind.SERVER, "Der Server hat das Speichern nicht bestätigt (${response.code}).")
            }
            etag
        }
    }

    fun delete(url: String, ifMatch: String) {
        val request = Request.Builder().url(parse(url)).delete().header("If-Match", ifMatch).build()
        call(request) { response ->
            if (response.code !in listOf(200, 202, 204)) {
                throw DavException(DavException.Kind.SERVER, "Der Server hat das Löschen nicht bestätigt (${response.code}).")
            }
            if (response.code == 200 && response.header("Content-Type").orEmpty().contains("html")) {
                throw DavException(DavException.Kind.SERVER, "Der Server hat das Löschen nicht bestätigt.")
            }
        }
    }

    private fun isAddressBook(r: DavResponse): Boolean =
        r.props["{$NS_DAV}resourcetype"]?.child(NS_CARD, "addressbook") != null

    private fun toBook(url: HttpUrl, r: DavResponse): RemoteBook {
        val name = r.props["{$NS_DAV}displayname"]?.textContent?.trim().orEmpty()
        return RemoteBook(
            url = url.toString(),
            displayName = name.ifEmpty { url.pathSegments.lastOrNull { it.isNotEmpty() } ?: "Adressbuch" },
            ctag = r.props["{$NS_CS}getctag"]?.textContent?.trim()?.takeIf { it.isNotEmpty() },
            syncToken = r.props["{$NS_DAV}sync-token"]?.textContent?.trim()?.takeIf { it.isNotEmpty() },
        )
    }

    private fun hrefs(r: DavResponse, ns: String, name: String, relativeTo: HttpUrl): List<HttpUrl> =
        r.props["{$ns}$name"]?.children()
            ?.filter { it.namespaceURI == NS_DAV && it.localName == "href" }
            ?.mapNotNull { relativeTo.resolve(it.textContent.trim()) }
            .orEmpty()

    private fun propfind(url: HttpUrl, depth: Int, props: String): Pair<HttpUrl, Multistatus> {
        val body = """<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:" xmlns:card="urn:ietf:params:xml:ns:carddav" xmlns:cs="http://calendarserver.org/ns/">
  <d:prop>$props</d:prop>
</d:propfind>"""
        val (finalUrl, text) = execute("PROPFIND", url, body, mapOf("Depth" to depth.toString()))
        return finalUrl to DavXml.parse(text)
    }

    /** Runs a WebDAV request with an XML body and follows redirects while keeping the method. */
    private fun execute(
        method: String,
        url: HttpUrl,
        body: String,
        headers: Map<String, String>,
        syncReport: Boolean = false,
    ): Pair<HttpUrl, String> {
        var current = url
        repeat(6) {
            val request = Request.Builder().url(current)
                .method(method, body.toRequestBody(XML))
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            val response = try {
                http.newCall(request).execute()
            } catch (e: IOException) {
                throw DavException(DavException.Kind.NETWORK, "Der Server ist nicht erreichbar.", e)
            }
            response.use { r ->
                if (r.code in 300..399) {
                    val next = r.header("Location")?.let { current.resolve(it) }
                        ?: throw DavException(DavException.Kind.SERVER, "Der Server leitet ohne Ziel weiter.")
                    current = next
                    return@repeat
                }
                val text = try {
                    r.body?.string().orEmpty()
                } catch (e: IOException) {
                    throw DavException(DavException.Kind.NETWORK, "Die Verbindung wurde unterbrochen.", e)
                }
                if (syncReport && r.code in listOf(403, 409, 412, 507) && text.contains("valid-sync-token")) {
                    throw DavException(DavException.Kind.INVALID_SYNC_TOKEN, "Der Abgleichstand ist auf dem Server nicht mehr bekannt.")
                }
                if (r.code != 207) throw errorFor(r.code)
                return current to text
            }
        }
        throw DavException(DavException.Kind.SERVER, "Zu viele Weiterleitungen.")
    }

    private fun <T> call(request: Request, onSuccess: (okhttp3.Response) -> T): T {
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw DavException(DavException.Kind.NETWORK, "Der Server ist nicht erreichbar.", e)
        }
        response.use { r ->
            if (!r.isSuccessful) throw errorFor(r.code)
            return onSuccess(r)
        }
    }

    private fun errorFor(code: Int): DavException = when (code) {
        401, 403 -> DavException(DavException.Kind.UNAUTHORIZED, "Anmeldung abgelehnt. Bitte Benutzername und Passwort prüfen.")
        404, 410 -> DavException(DavException.Kind.NOT_FOUND, "Unter dieser Adresse wurde nichts gefunden.")
        412 -> DavException(DavException.Kind.PRECONDITION_FAILED, "Der Eintrag wurde auf dem Server geändert.")
        else -> DavException(DavException.Kind.SERVER, "Der Server antwortet mit einem Fehler ($code).")
    }

    private fun parse(url: String): HttpUrl =
        url.toHttpUrlOrNull() ?: throw DavException(DavException.Kind.SERVER, "Ungültige Adresse: $url")

    companion object {
        private val XML = "application/xml; charset=utf-8".toMediaType()
        private val VCARD = "text/vcard; charset=utf-8".toMediaType()

        /** Accepts addresses typed without scheme or trailing slash. */
        fun normalizeBase(input: String): HttpUrl {
            var text = input.trim()
            if (!text.contains("://")) text = "https://$text"
            val url = text.toHttpUrlOrNull()
                ?: throw DavException(DavException.Kind.SERVER, "Ungültige Adresse: $input")
            return url
        }
    }
}
