package de.timompf.secretcontacts.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val name: String,
    /** Index into the eight book colors. */
    val color: Int = 0,
    val visibleToOtherApps: Boolean = false,
    val defaultSim: String? = null,
    val syncToken: String? = null,
    val lastSync: Long = 0,
    val lastError: String? = null,
) {
    /** Local books live only on this device and are never synced. */
    val isLocal: Boolean get() = url.startsWith(LOCAL_PREFIX)

    companion object {
        const val LOCAL_PREFIX = "local:"
    }
}

@Entity(
    tableName = "contacts",
    foreignKeys = [ForeignKey(entity = BookEntity::class, parentColumns = ["id"], childColumns = ["bookId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("bookId"), Index("href")],
)
data class ContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val uid: String,
    val href: String? = null,
    val etag: String? = null,
    /** The complete vCard as it came from the server, including fields the app does not know. */
    val vcard: String,
    /** SYNCED, NEW, DIRTY or DELETED. */
    val state: String,
    val sim: String? = null,
    val displayName: String,
    val sortKey: String,
    val organization: String = "",
    /** Lower-case text for the search: name, organization, numbers. */
    val searchText: String = "",
    /** Changes whenever the vCard changes, used to refresh the copy in the Android contact store. */
    val contentHash: String = "",
    /** Override of the book's visibility: VISIBLE, HIDDEN or null. Derived from the vCard. */
    val visibility: String? = null,
    /** Sort key with the first name first. */
    @ColumnInfo(defaultValue = "") val sortKeyGiven: String = "",
    /** Derived from the vCard. */
    @ColumnInfo(defaultValue = "0") val favorite: Boolean = false,
)

@Entity(
    tableName = "phones",
    foreignKeys = [ForeignKey(entity = ContactEntity::class, parentColumns = ["id"], childColumns = ["contactId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("contactId"), Index("matchKey")],
)
data class PhoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactId: Long,
    val raw: String,
    val matchKey: String,
    val type: String,
)

/**
 * SIM for a single number of a contact. Kept apart from [PhoneEntity], whose rows are written anew with every
 * change of the contact.
 */
@Entity(
    tableName = "number_sims",
    primaryKeys = ["contactId", "matchKey"],
    foreignKeys = [ForeignKey(entity = ContactEntity::class, parentColumns = ["id"], childColumns = ["contactId"], onDelete = ForeignKey.CASCADE)],
)
data class NumberSimEntity(val contactId: Long, val matchKey: String, val sim: String)

/** Row of the contact list. */
data class ContactRow(
    val id: Long,
    val bookId: Long,
    val displayName: String,
    val sortKey: String,
    val organization: String,
    val searchText: String,
    val visibility: String?,
    val sortKeyGiven: String,
    val favorite: Boolean,
)

/** A number with the contact it belongs to. */
data class NumberOwner(
    val matchKey: String,
    val contactId: Long,
    val displayName: String,
    val bookId: Long,
    val sim: String?,
    val visibility: String?,
    /** SIM of this number, which wins over the one of the contact. */
    val numberSim: String?,
)

/** Tells whether a contact has changed without reading all of it. */
data class ContactVersion(val id: Long, val contentHash: String)

data class MirrorRow(
    val id: Long,
    val bookId: Long,
    val uid: String,
    val contentHash: String,
    @ColumnInfo(name = "visible") val visible: Boolean,
)
