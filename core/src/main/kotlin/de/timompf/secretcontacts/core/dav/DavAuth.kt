package de.timompf.secretcontacts.core.dav

import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Answers Basic and Digest challenges. After the first challenge the credentials are sent
 * with every request, so that each call needs only one round trip.
 */
internal class DavAuth(private val username: String, private val password: String) : Authenticator, Interceptor {

    private class DigestState(val realm: String, val nonce: String, val opaque: String?, val qop: String?, val algorithm: String?) {
        var count = 0
    }

    @Volatile private var basic = false
    @Volatile private var digest: DigestState? = null
    private val random = SecureRandom()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(HEADER) != null) return chain.proceed(request)
        val value = authorization(request) ?: return chain.proceed(request)
        return chain.proceed(request.newBuilder().header(HEADER, value).build())
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        if (attempts(response) >= 2) return null
        val challenges = response.headers("WWW-Authenticate")
        val digestChallenge = challenges.firstOrNull { it.trim().startsWith("Digest", ignoreCase = true) }
        val basicChallenge = challenges.firstOrNull { it.trim().startsWith("Basic", ignoreCase = true) }
        when {
            digestChallenge != null -> {
                val p = parse(digestChallenge.trim().substring(6))
                val nonce = p["nonce"] ?: return null
                val qop = p["qop"]?.split(',')?.map { it.trim() }?.firstOrNull { it == "auth" }
                if (p["qop"] != null && qop == null) return null
                val stale = p["stale"].equals("true", ignoreCase = true)
                // A second challenge that is not about a stale nonce means the password is wrong.
                if (response.request.header(HEADER)?.startsWith("Digest") == true && !stale) return null
                digest = DigestState(p["realm"].orEmpty(), nonce, p["opaque"], qop, p["algorithm"])
                basic = false
            }
            basicChallenge != null -> {
                if (response.request.header(HEADER)?.startsWith("Basic") == true) return null
                basic = true
                digest = null
            }
            else -> return null
        }
        val value = authorization(response.request) ?: return null
        return response.request.newBuilder().header(HEADER, value).build()
    }

    private fun attempts(response: Response): Int {
        var r: Response? = response.priorResponse
        var n = 0
        while (r != null) {
            n++
            r = r.priorResponse
        }
        return n
    }

    private fun authorization(request: Request): String? {
        val d = digest
        return when {
            d != null -> digestHeader(d, request)
            basic -> Credentials.basic(username, password, Charsets.UTF_8)
            else -> null
        }
    }

    private fun digestHeader(d: DigestState, request: Request): String {
        val uri = request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: "")
        val nc = synchronized(d) { "%08x".format(++d.count) }
        val cnonce = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        var ha1 = md5("$username:${d.realm}:$password")
        if (d.algorithm.equals("MD5-sess", ignoreCase = true)) ha1 = md5("$ha1:${d.nonce}:$cnonce")
        val ha2 = md5("${request.method}:$uri")
        val response = if (d.qop != null) md5("$ha1:${d.nonce}:$nc:$cnonce:${d.qop}:$ha2") else md5("$ha1:${d.nonce}:$ha2")
        return buildString {
            append("Digest username=\"").append(quote(username)).append("\", realm=\"").append(quote(d.realm))
            append("\", nonce=\"").append(d.nonce).append("\", uri=\"").append(uri).append("\", response=\"").append(response).append('"')
            if (d.qop != null) append(", qop=").append(d.qop).append(", nc=").append(nc).append(", cnonce=\"").append(cnonce).append('"')
            if (d.opaque != null) append(", opaque=\"").append(d.opaque).append('"')
            if (d.algorithm != null) append(", algorithm=").append(d.algorithm)
        }
    }

    private fun quote(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    private fun parse(params: String): Map<String, String> {
        val map = HashMap<String, String>()
        val regex = Regex("(\\w+)\\s*=\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^,\\s]+))")
        for (m in regex.findAll(params)) {
            map[m.groupValues[1].lowercase()] = if (m.groups[2] != null) m.groupValues[2].replace("\\\"", "\"") else m.groupValues[3]
        }
        return map
    }

    private companion object {
        const val HEADER = "Authorization"
    }
}
