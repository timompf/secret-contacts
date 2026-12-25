package de.timompf.secretcontacts.core.sync

enum class SyncState { SYNCED, NEW, DIRTY, DELETED }

data class StoredContact(
    val id: Long,
    val bookId: Long,
    val uid: String,
    /** Absolute URL on the server, null while the contact has never been uploaded. */
    val href: String?,
    val etag: String?,
    val vcard: String,
    val state: SyncState,
)

data class StoredBook(val id: Long, val url: String, val syncToken: String?)

/** What the sync engine needs from the local database. */
interface SyncStore {
    /** Contacts of the book with local changes (state other than SYNCED). */
    fun pending(bookId: Long): List<StoredContact>

    /** All contacts of the book that exist on the server, by href. */
    fun byHref(bookId: Long): Map<String, StoredContact>

    /** Stores the server version, replacing whatever is there for that href. The result is SYNCED. */
    fun upsertFromServer(bookId: Long, href: String, etag: String, vcard: String)

    /**
     * Marks the contact as uploaded, but only if it still holds exactly [vcard]. Returns false when the
     * contact was edited or removed while the upload was running.
     */
    fun markSynced(id: Long, href: String, etag: String?, vcard: String): Boolean

    /**
     * Records where an uploaded contact lives on the server without touching its pending change.
     * Returns false when the contact no longer exists locally.
     */
    fun attachRemote(id: Long, href: String, etag: String?): Boolean

    fun deleteLocal(id: Long)

    fun setSyncToken(bookId: Long, token: String?)
}

data class SyncReport(
    val uploaded: Int = 0,
    val downloaded: Int = 0,
    val deleted: Int = 0,
    /** Display names of contacts whose local change lost against the server. */
    val conflicts: List<String> = emptyList(),
)
