package de.timompf.secretcontacts.core.sync

import de.timompf.secretcontacts.core.dav.DavClient
import de.timompf.secretcontacts.core.dav.DavException
import de.timompf.secretcontacts.core.dav.RemoteEntry
import de.timompf.secretcontacts.core.vcard.VCardMapper
import java.util.UUID

/**
 * Two-way sync of one address book. Local changes go up first, guarded by ETags, then server
 * changes come down. When both sides changed a contact, the server wins and the name is reported.
 *
 * Network, login and server errors are thrown as [DavException]; nothing local is lost then.
 */
class SyncEngine(private val dav: DavClient, private val store: SyncStore) {

    fun syncBook(book: StoredBook): SyncReport {
        val bookUrl = if (book.url.endsWith("/")) book.url else book.url + "/"
        val conflicts = ArrayList<String>()
        val refetch = LinkedHashSet<String>()
        var uploaded = 0
        var deleted = 0

        for (c in store.pending(book.id)) {
            // An edited contact that never reached the server is still a new one.
            val state = if (c.state == SyncState.DIRTY && c.href == null) SyncState.NEW else c.state
            when (state) {
                SyncState.NEW -> {
                    val href = c.href ?: (bookUrl + fileName(c.uid))
                    try {
                        val etag = dav.put(href, c.vcard, null)
                        uploaded++
                        if (store.markSynced(c.id, href, etag, c.vcard)) {
                            if (etag == null) refetch += href
                        } else if (!store.attachRemote(c.id, href, etag)) {
                            // Removed or moved away while the upload ran: take it off the server again,
                            // otherwise the download below would bring it back into this book.
                            try {
                                dav.delete(href, etag ?: "*")
                            } catch (e: DavException) {
                                if (e.kind != DavException.Kind.NOT_FOUND) throw e
                            }
                        }
                    } catch (e: DavException) {
                        if (e.kind != DavException.Kind.PRECONDITION_FAILED) throw e
                        // A card with this name already exists on the server: take that one.
                        store.attachRemote(c.id, href, null)
                        refetch += href
                        conflicts += name(c.vcard)
                    }
                }
                SyncState.DIRTY -> {
                    val href = c.href!!
                    try {
                        val etag = dav.put(href, c.vcard, c.etag ?: "*")
                        uploaded++
                        if (store.markSynced(c.id, href, etag, c.vcard)) {
                            if (etag == null) refetch += href
                        } else {
                            // Edited or deleted again during the upload: keep that change for the next run.
                            store.attachRemote(c.id, href, etag)
                        }
                    } catch (e: DavException) {
                        when (e.kind) {
                            DavException.Kind.PRECONDITION_FAILED -> {
                                refetch += href
                                conflicts += name(c.vcard)
                            }
                            DavException.Kind.NOT_FOUND -> {
                                store.deleteLocal(c.id)
                                deleted++
                                conflicts += name(c.vcard)
                            }
                            else -> throw e
                        }
                    }
                }
                SyncState.DELETED -> {
                    val href = c.href
                    if (href == null) {
                        store.deleteLocal(c.id)
                        continue
                    }
                    try {
                        dav.delete(href, c.etag ?: "*")
                        store.deleteLocal(c.id)
                        uploaded++
                    } catch (e: DavException) {
                        when (e.kind) {
                            DavException.Kind.NOT_FOUND -> store.deleteLocal(c.id)
                            DavException.Kind.PRECONDITION_FAILED -> {
                                // Changed on the server in the meantime: the contact comes back.
                                refetch += href
                                conflicts += name(c.vcard)
                            }
                            else -> throw e
                        }
                    }
                }
                SyncState.SYNCED -> Unit
            }
        }

        if (refetch.isNotEmpty()) {
            val cards = dav.multiget(bookUrl, refetch.toList())
            for (card in cards) store.upsertFromServer(book.id, card.href, card.etag, card.vcard)
            val found = cards.map { it.href }.toSet()
            val local = store.byHref(book.id)
            for (missing in refetch - found) {
                local[missing]?.let {
                    store.deleteLocal(it.id)
                    deleted++
                }
            }
        }

        // Download.
        var changed: List<RemoteEntry>
        var deletedHrefs: List<String>
        var newToken: String?
        val token = book.syncToken
        val delta = if (token != null) {
            try {
                dav.syncDelta(bookUrl, token)
            } catch (e: DavException) {
                if (e.kind != DavException.Kind.INVALID_SYNC_TOKEN) throw e
                null
            }
        } else null

        if (delta != null) {
            changed = delta.changed
            deletedHrefs = delta.deletedHrefs
            newToken = delta.newToken ?: token
        } else {
            // Token first: changes that happen while listing are then reported again next time.
            newToken = dav.currentSyncToken(bookUrl)
            val entries = dav.listEntries(bookUrl)
            val remote = entries.map { it.href }.toSet()
            changed = entries
            deletedHrefs = store.byHref(book.id).keys.filter { it !in remote }
        }

        val local = store.byHref(book.id)
        val wanted = changed.filter { local[it.href]?.etag != it.etag }.map { it.href }
        var downloaded = 0
        if (wanted.isNotEmpty()) {
            for (card in dav.multiget(bookUrl, wanted)) {
                store.upsertFromServer(book.id, card.href, card.etag, card.vcard)
                downloaded++
            }
        }
        for (href in deletedHrefs) {
            val row = local[href] ?: continue
            if (row.state == SyncState.DIRTY) conflicts += name(row.vcard)
            store.deleteLocal(row.id)
            deleted++
        }
        store.setSyncToken(book.id, newToken)
        return SyncReport(uploaded, downloaded, deleted, conflicts)
    }

    private fun name(vcard: String): String =
        runCatching { VCardMapper.parse(vcard).displayName }.getOrDefault("Unbekannter Kontakt")

    private fun fileName(uid: String): String {
        val safe = uid.takeIf { it.isNotEmpty() && it.length <= 100 && it.all { ch -> ch.isLetterOrDigit() && ch.code < 128 || ch in "._-" } }
        return (safe ?: UUID.randomUUID().toString()) + ".vcf"
    }
}
