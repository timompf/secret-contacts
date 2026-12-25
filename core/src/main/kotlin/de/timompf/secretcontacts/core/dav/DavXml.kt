package de.timompf.secretcontacts.core.dav

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

internal const val NS_DAV = "DAV:"
internal const val NS_CARD = "urn:ietf:params:xml:ns:carddav"
internal const val NS_CS = "http://calendarserver.org/ns/"

internal class DavResponse(val href: String, val status: Int?, val props: Map<String, Element>)

internal class Multistatus(val responses: List<DavResponse>, val syncToken: String?)

internal object DavXml {

    fun escape(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun parse(body: String): Multistatus {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        factory.isExpandEntityReferences = false
        for (feature in listOf(
            "http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
        )) {
            runCatching { factory.setFeature(feature.first, feature.second) }
        }
        val doc = try {
            factory.newDocumentBuilder().apply { setErrorHandler(null) }.parse(InputSource(StringReader(body)))
        } catch (e: Exception) {
            throw DavException(DavException.Kind.SERVER, "Die Antwort des Servers ist kein gültiges WebDAV-XML.", e)
        }
        val root = doc.documentElement
        if (root == null || root.namespaceURI != NS_DAV || root.localName != "multistatus") {
            throw DavException(DavException.Kind.SERVER, "Die Antwort des Servers ist keine WebDAV-Antwort.")
        }
        val responses = ArrayList<DavResponse>()
        var token: String? = null
        for (child in root.children()) {
            if (child.namespaceURI != NS_DAV) continue
            when (child.localName) {
                "sync-token" -> token = child.textContent.trim().ifEmpty { null }
                "response" -> parseResponse(child)?.let(responses::add)
            }
        }
        return Multistatus(responses, token)
    }

    private fun parseResponse(e: Element): DavResponse? {
        val href = e.child(NS_DAV, "href")?.textContent?.trim() ?: return null
        var status = e.child(NS_DAV, "status")?.textContent?.let(::statusCode)
        val props = HashMap<String, Element>()
        for (propstat in e.children().filter { it.namespaceURI == NS_DAV && it.localName == "propstat" }) {
            val code = propstat.child(NS_DAV, "status")?.textContent?.let(::statusCode) ?: 200
            if (code !in 200..299) continue
            val prop = propstat.child(NS_DAV, "prop") ?: continue
            for (p in prop.children()) props["{${p.namespaceURI}}${p.localName}"] = p
            if (status == null) status = code
        }
        return DavResponse(href, status, props)
    }

    private fun statusCode(line: String): Int? = Regex("\\s(\\d{3})(\\s|$)").find(line.trim())?.groupValues?.get(1)?.toInt()

    fun Element.children(): List<Element> {
        val list = ArrayList<Element>()
        var n: Node? = firstChild
        while (n != null) {
            if (n is Element) list += n
            n = n.nextSibling
        }
        return list
    }

    fun Element.child(ns: String, name: String): Element? =
        children().firstOrNull { it.namespaceURI == ns && it.localName == name }
}
