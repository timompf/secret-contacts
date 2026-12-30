package de.timompf.secretcontacts.mirror

import android.Manifest
import android.accounts.Account
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import androidx.core.content.ContextCompat
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.mirror.MirrorPlanner
import de.timompf.secretcontacts.core.mirror.MirrorSource
import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.vcard.VCardMapper
import de.timompf.secretcontacts.data.db.AppDatabase

/**
 * Keeps a one-way copy of the visible books in the Android contact store, under the app's own account.
 * The copy is derived from the database on every run and never read back, so it repairs itself.
 * Every query, insert and delete is restricted to the app's own account type.
 */
class ContactsMirror(private val context: Context, private val db: AppDatabase) {

    private val accountName: String get() = context.getString(R.string.app_name)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Brings the Android contact store in line with the database. Safe to call at any time and from any thread except main. */
    @Synchronized
    fun reconcile() {
        val rows = db.contacts().mirrorRows()
        val anyVisible = rows.any { it.visible } || db.books().all().any { it.visibleToOtherApps }
        val manager = AccountManager.get(context)
        if (!hasPermission()) {
            // Without the contacts permission single entries cannot be removed. Removing the app's own
            // account needs no permission and makes Android drop everything that belongs to it.
            if (!anyVisible) manager.getAccountsByType(ACCOUNT_TYPE).forEach { runCatching { manager.removeAccountExplicitly(it) } }
            return
        }
        val account = Account(accountName, ACCOUNT_TYPE)
        val exists = manager.getAccountsByType(ACCOUNT_TYPE).isNotEmpty()
        if (!anyVisible && !exists) return
        if (!exists) {
            if (!manager.addAccountExplicitly(account, null, null)) return
            ContentResolver.setIsSyncable(account, ContactsContract.AUTHORITY, 1)
            ContentResolver.setSyncAutomatically(account, ContactsContract.AUTHORITY, false)
            // Without this row, contacts that belong to no group stay invisible in other apps.
            val settings = ContentValues().apply {
                put(ContactsContract.Settings.ACCOUNT_NAME, account.name)
                put(ContactsContract.Settings.ACCOUNT_TYPE, account.type)
                put(ContactsContract.Settings.UNGROUPED_VISIBLE, 1)
            }
            runCatching { context.contentResolver.insert(asSyncAdapter(ContactsContract.Settings.CONTENT_URI, account), settings) }
        }

        val mirrored = HashMap<String, String>()
        val rawIds = HashMap<String, Long>()
        context.contentResolver.query(
            asSyncAdapter(RawContacts.CONTENT_URI, account),
            arrayOf(RawContacts._ID, RawContacts.SOURCE_ID, RawContacts.SYNC1),
            "${RawContacts.ACCOUNT_TYPE} = ? AND ${RawContacts.DELETED} = 0",
            arrayOf(ACCOUNT_TYPE),
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                val sourceId = c.getString(1) ?: "raw-${c.getLong(0)}"
                mirrored[sourceId] = c.getString(2).orEmpty()
                rawIds[sourceId] = c.getLong(0)
            }
        }

        val sources = rows.map { MirrorSource("${it.bookId}:${it.uid}", it.visible, it.contentHash) }
        val plan = MirrorPlanner.plan(sources, mirrored)
        if (!plan.isEmpty) {
            val contactIds = rows.associate { "${it.bookId}:${it.uid}" to it.id }
            for (sourceId in plan.delete + plan.update) {
                val rawId = rawIds[sourceId] ?: continue
                context.contentResolver.delete(
                    asSyncAdapter(RawContacts.CONTENT_URI, account),
                    "${RawContacts._ID} = ? AND ${RawContacts.ACCOUNT_TYPE} = ?",
                    arrayOf(rawId.toString(), ACCOUNT_TYPE),
                )
            }
            for (sourceId in plan.insert + plan.update) {
                val contactId = contactIds[sourceId] ?: continue
                val entity = db.contacts().get(contactId) ?: continue
                // Check again right before writing: the book may have been hidden while this loop runs.
                val bookVisible = db.books().get(entity.bookId)?.visibleToOtherApps ?: continue
                if (entity.state == "DELETED" || !Visibility.effective(entity.visibility, bookVisible)) continue
                val data = runCatching { VCardMapper.parse(entity.vcard) }.getOrNull() ?: continue
                runCatching { insert(account, sourceId, entity.contentHash, data) }
            }
        }

        if (!anyVisible) {
            // Nothing is visible any more: remove the account, which also removes any leftovers.
            runCatching { manager.removeAccountExplicitly(account) }
        }
    }

    private fun insert(account: Account, sourceId: String, hash: String, d: ContactData) {
        val ops = ArrayList<ContentProviderOperation>()
        ops += ContentProviderOperation.newInsert(asSyncAdapter(RawContacts.CONTENT_URI, account))
            .withValue(RawContacts.ACCOUNT_NAME, account.name)
            .withValue(RawContacts.ACCOUNT_TYPE, account.type)
            .withValue(RawContacts.SOURCE_ID, sourceId)
            .withValue(RawContacts.SYNC1, hash)
            .withValue(RawContacts.RAW_CONTACT_IS_READ_ONLY, 1)
            .withValue(RawContacts.STARRED, if (d.favorite) 1 else 0)
            .build()

        fun data(mime: String, values: Map<String, Any?>) {
            val builder = ContentProviderOperation.newInsert(asSyncAdapter(Data.CONTENT_URI, account))
                .withValueBackReference(Data.RAW_CONTACT_ID, 0)
                .withValue(Data.MIMETYPE, mime)
            for ((k, v) in values) if (v != null) builder.withValue(k, v)
            ops += builder.build()
        }

        data(
            CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            mapOf(
                CommonDataKinds.StructuredName.GIVEN_NAME to d.givenName.ifBlank { null },
                CommonDataKinds.StructuredName.FAMILY_NAME to d.familyName.ifBlank { null },
                CommonDataKinds.StructuredName.DISPLAY_NAME to d.displayName,
            ),
        )
        if (d.organization.isNotBlank()) {
            data(CommonDataKinds.Organization.CONTENT_ITEM_TYPE, mapOf(CommonDataKinds.Organization.COMPANY to d.organization))
        }
        for (p in d.phones) {
            val type = when (p.type) {
                ValueType.CELL -> CommonDataKinds.Phone.TYPE_MOBILE
                ValueType.HOME -> CommonDataKinds.Phone.TYPE_HOME
                ValueType.WORK -> CommonDataKinds.Phone.TYPE_WORK
                else -> CommonDataKinds.Phone.TYPE_OTHER
            }
            data(CommonDataKinds.Phone.CONTENT_ITEM_TYPE, mapOf(CommonDataKinds.Phone.NUMBER to p.value, CommonDataKinds.Phone.TYPE to type))
        }
        for (e in d.emails) {
            val type = when (e.type) {
                ValueType.HOME -> CommonDataKinds.Email.TYPE_HOME
                ValueType.WORK -> CommonDataKinds.Email.TYPE_WORK
                else -> CommonDataKinds.Email.TYPE_OTHER
            }
            data(CommonDataKinds.Email.CONTENT_ITEM_TYPE, mapOf(CommonDataKinds.Email.ADDRESS to e.value, CommonDataKinds.Email.TYPE to type))
        }
        for (a in d.addresses) {
            val type = when (a.type) {
                ValueType.WORK -> CommonDataKinds.StructuredPostal.TYPE_WORK
                ValueType.HOME -> CommonDataKinds.StructuredPostal.TYPE_HOME
                else -> CommonDataKinds.StructuredPostal.TYPE_OTHER
            }
            data(
                CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
                mapOf(
                    CommonDataKinds.StructuredPostal.STREET to a.street.ifBlank { null },
                    CommonDataKinds.StructuredPostal.POSTCODE to a.postalCode.ifBlank { null },
                    CommonDataKinds.StructuredPostal.CITY to a.city.ifBlank { null },
                    CommonDataKinds.StructuredPostal.COUNTRY to a.country.ifBlank { null },
                    CommonDataKinds.StructuredPostal.TYPE to type,
                ),
            )
        }
        d.birthday?.let {
            data(
                CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                mapOf(CommonDataKinds.Event.START_DATE to it, CommonDataKinds.Event.TYPE to CommonDataKinds.Event.TYPE_BIRTHDAY),
            )
        }
        if (d.note.isNotBlank()) data(CommonDataKinds.Note.CONTENT_ITEM_TYPE, mapOf(CommonDataKinds.Note.NOTE to d.note))
        // Large photos would exceed the size limit of one provider call.
        d.photo?.takeIf { it.size <= MAX_PHOTO_BYTES }?.let {
            data(CommonDataKinds.Photo.CONTENT_ITEM_TYPE, mapOf(CommonDataKinds.Photo.PHOTO to it))
        }
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
    }

    private fun asSyncAdapter(uri: Uri, account: Account): Uri = uri.buildUpon()
        .appendQueryParameter(ContactsContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(RawContacts.ACCOUNT_NAME, account.name)
        .appendQueryParameter(RawContacts.ACCOUNT_TYPE, account.type)
        .build()

    companion object {
        const val ACCOUNT_TYPE = "de.timompf.secretcontacts.account"
        private const val MAX_PHOTO_BYTES = 400_000
    }
}
