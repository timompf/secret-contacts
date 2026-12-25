package de.timompf.secretcontacts.calls

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract.Directory
import android.provider.ContactsContract.PhoneLookup
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.mirror.ContactsMirror

/**
 * Experiment, off by default: a contact directory the phone app may ask for the name of one number.
 * It answers nothing but lookups of a single number, and only while the user has switched it on,
 * because every app with the contacts permission could ask the same question.
 */
class HiddenDirectoryProvider : ContentProvider() {
    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTHORITY, "directories", DIRECTORIES)
        addURI(AUTHORITY, "phone_lookup/*", PHONE_LOOKUP)
    }

    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val app = context?.applicationContext as? App ?: return null
        val enabled = runCatching { app.prefs.directoryEnabled }.getOrDefault(false)
        return when (matcher.match(uri)) {
            DIRECTORIES -> {
                val columns = projection?.map { it } ?: listOf(Directory.ACCOUNT_NAME, Directory.ACCOUNT_TYPE, Directory.DISPLAY_NAME)
                val cursor = MatrixCursor(columns.toTypedArray())
                if (enabled) {
                    cursor.addRow(columns.map { column ->
                        when (column) {
                            Directory.ACCOUNT_NAME -> app.getString(R.string.app_name)
                            Directory.ACCOUNT_TYPE -> ContactsMirror.ACCOUNT_TYPE
                            Directory.DISPLAY_NAME -> app.getString(R.string.app_name)
                            Directory.TYPE_RESOURCE_ID -> R.string.app_name
                            Directory.EXPORT_SUPPORT -> Directory.EXPORT_SUPPORT_NONE
                            Directory.SHORTCUT_SUPPORT -> Directory.SHORTCUT_SUPPORT_NONE
                            Directory.PHOTO_SUPPORT -> Directory.PHOTO_SUPPORT_NONE
                            else -> null
                        }
                    })
                }
                cursor
            }
            PHONE_LOOKUP -> {
                val columns = projection?.map { it } ?: listOf(PhoneLookup._ID, PhoneLookup.DISPLAY_NAME, PhoneLookup.NUMBER)
                val cursor = MatrixCursor(columns.toTypedArray())
                if (!enabled) return cursor
                val number = uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: return cursor
                val owner = runCatching { app.repository.ownerOf(number) }.getOrNull() ?: return cursor
                cursor.addRow(columns.map { column ->
                    when (column) {
                        PhoneLookup._ID, PhoneLookup.CONTACT_ID -> owner.contactId
                        PhoneLookup.DISPLAY_NAME -> owner.displayName
                        PhoneLookup.NUMBER -> number
                        PhoneLookup.LOOKUP_KEY -> "secret-${owner.contactId}"
                        PhoneLookup.TYPE -> android.provider.ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
                        else -> null
                    }
                })
                cursor
            }
            else -> null
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        const val AUTHORITY = "de.timompf.secretcontacts.directory"
        private const val DIRECTORIES = 1
        private const val PHONE_LOOKUP = 2
    }
}
