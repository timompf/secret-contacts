package de.timompf.secretcontacts.core.duplicates

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import java.util.Locale

/** Makes one contact out of several, without dropping anything silently. */
object ContactMerger {

    /**
     * The first of [contacts] is the one that is kept, its values win. The name comes from the contact at [nameFrom].
     * Values with room for only one go into the note when they differ. Of several photos the first one stays.
     * UID and visibility are those of the first contact and up to the caller.
     */
    fun merge(contacts: List<ContactData>, nameFrom: Int, region: String): ContactData {
        val kept = contacts.first()
        val name = contacts[nameFrom]
        val organization = contacts.map { it.organization.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val birthdays = contacts.mapNotNull { it.birthday }.distinct()
        // The same day with the year says more than without it.
        val birthday = birthdays.firstOrNull()?.let { first -> birthdays.firstOrNull { !it.startsWith("--") && it.endsWith(first.takeLast(5)) } ?: first }

        val notes = contacts.map { it.note.trim() }.filter { it.isNotEmpty() }.distinct().toMutableList()
        val nameWords = words(fullName(name))
        contacts.map(::fullName).distinct().filterNot { nameWords.containsAll(words(it)) }.mapTo(notes) { "Weiterer Name: $it" }
        contacts.map { it.organization.trim() }.filter { it.isNotEmpty() && !it.equals(organization, ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }.mapTo(notes) { "Weitere Firma: $it" }
        birthdays.filterNot { it == birthday || (it.startsWith("--") && birthday?.takeLast(5) == it.takeLast(5)) }
            .mapTo(notes) { "Weiterer Geburtstag: ${readable(it)}" }

        return kept.copy(
            givenName = name.givenName,
            familyName = name.familyName,
            organization = organization,
            phones = contacts.flatMap { it.phones }.distinctBy { p -> PhoneNumbers.matchKey(p.value, region).ifEmpty { p.value } },
            emails = contacts.flatMap { it.emails }.distinctBy { DuplicateFinder.emailKey(it.value) },
            addresses = contacts.flatMap { it.addresses }.distinctBy(::addressKey),
            birthday = birthday,
            note = notes.joinToString("\n"),
            photo = contacts.firstNotNullOfOrNull { it.photo },
            favorite = contacts.any { it.favorite },
        )
    }

    private fun fullName(c: ContactData) = "${c.givenName.trim()} ${c.familyName.trim()}".trim()

    private fun words(text: String) = text.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()

    private fun addressKey(a: PostalAddress) =
        listOf(a.street, a.postalCode, a.city, a.country).map { it.trim().lowercase(Locale.ROOT) }

    private fun readable(iso: String): String {
        val (month, day) = iso.takeLast(5).split("-")
        return if (iso.startsWith("--")) "$day.$month." else "$day.$month.${iso.take(4)}"
    }
}
