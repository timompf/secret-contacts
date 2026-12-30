package de.timompf.secretcontacts.data

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.core.vcard.VCardMapper
import de.timompf.secretcontacts.data.db.AppDatabase
import de.timompf.secretcontacts.data.db.ContactEntity
import de.timompf.secretcontacts.data.db.PhoneEntity
import java.security.MessageDigest
import java.util.Locale

/** Writes a contact together with the columns derived from its vCard (name, search text, numbers). */
class ContactIndexer(private val db: AppDatabase, private val region: () -> String) {

    /** Inserts or updates [entity] (by id) and refreshes its derived data. Returns the row id. */
    fun store(entity: ContactEntity, parsed: ContactData? = null): Long {
        val data = parsed ?: runCatching { VCardMapper.parse(entity.vcard) }.getOrNull()
        val region = region()
        val filled = entity.copy(
            uid = data?.uid ?: entity.uid.ifEmpty { entity.href.orEmpty() },
            displayName = data?.displayName ?: "Unlesbarer Kontakt",
            sortKey = data?.sortKey ?: "\uFFFF",
            organization = data?.organization.orEmpty(),
            searchText = data?.let { d ->
                (listOf(d.displayName, d.organization) + d.phones.map { p -> p.value.filter(Char::isDigit) } + d.emails.map { it.value })
                    .joinToString(" ").lowercase(Locale.ROOT)
            }.orEmpty(),
            contentHash = hash(entity.vcard),
            visibility = data?.visibility,
            sortKeyGiven = data?.sortKeyGiven ?: "\uFFFF",
            favorite = data?.favorite ?: false,
        )
        var id = filled.id
        db.runInTransaction {
            if (id == 0L) id = db.contacts().insert(filled) else db.contacts().update(filled)
            db.contacts().deletePhones(id)
            val phones = data?.phones.orEmpty().mapNotNull { p ->
                val key = PhoneNumbers.matchKey(p.value, region)
                if (key.isEmpty()) null else PhoneEntity(contactId = id, raw = p.value, matchKey = key, type = p.type)
            }
            if (phones.isNotEmpty()) db.contacts().insertPhones(phones)
        }
        return id
    }

    private fun hash(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
