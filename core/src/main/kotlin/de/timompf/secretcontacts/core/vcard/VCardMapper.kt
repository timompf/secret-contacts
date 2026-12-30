package de.timompf.secretcontacts.core.vcard

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import ezvcard.Ezvcard
import ezvcard.VCard
import ezvcard.VCardVersion
import ezvcard.parameter.AddressType
import ezvcard.parameter.EmailType
import ezvcard.parameter.ImageType
import ezvcard.parameter.TelephoneType
import ezvcard.property.Address
import ezvcard.property.Birthday
import ezvcard.property.Email
import ezvcard.property.Photo
import ezvcard.property.StructuredName
import ezvcard.property.Telephone
import ezvcard.property.Uid
import ezvcard.util.PartialDate
import java.time.LocalDate
import java.time.temporal.Temporal
import java.util.UUID

data class ParsedCard(val data: ContactData, val vcard: String)

data class ParseResult(val contacts: List<ParsedCard>, val failed: Int)

/** Translates between vCard text and [ContactData], keeping properties the app does not know. */
object VCardMapper {
    /** Stored in the vCard so that the override survives a reinstall and never falls back to „visible“ unnoticed. */
    const val VISIBILITY = "X-SECRETCONTACTS-VISIBILITY"
    /** Stored in the vCard, so that favorites are synced and survive a reinstall. */
    const val FAVORITE = "X-SECRETCONTACTS-FAVORITE"
    private const val FAVORITE_VALUE = "1"
    private const val OMIT_YEAR = "X-APPLE-OMIT-YEAR"
    private const val OMIT_YEAR_VALUE = 1604

    fun parse(vcard: String): ContactData {
        val card = Ezvcard.parse(vcard).first() ?: throw IllegalArgumentException("Keine vCard gefunden")
        return toData(card)
    }

    /** Parses a file with any number of vCards. Entries that cannot be read are counted, not thrown. */
    fun parseAll(text: String): ParseResult {
        val begins = Regex("(?im)^BEGIN:VCARD\\s*$").findAll(text).count()
        val cards = try {
            Ezvcard.parse(text).all()
        } catch (e: Exception) {
            emptyList()
        }
        val result = ArrayList<ParsedCard>(cards.size)
        var failed = 0
        for (card in cards) {
            try {
                val data = toData(card)
                if (isEmpty(data)) {
                    failed++
                } else {
                    if (card.uid == null) card.uid = Uid(data.uid)
                    result += ParsedCard(data, serialize(card))
                }
            } catch (e: Exception) {
                failed++
            }
        }
        val unread = (begins - cards.size).coerceAtLeast(0)
        return ParseResult(result, failed + unread)
    }

    /**
     * Writes [data] as vCard. With [original] the known fields are replaced in that card and
     * everything else (unknown properties, version) is kept. Without it a new vCard 3.0 is created.
     */
    fun write(data: ContactData, original: String?): String {
        val card = original?.let { runCatching { Ezvcard.parse(it).first() }.getOrNull() } ?: VCard(VCardVersion.V3_0)
        apply(card, data)
        return serialize(card)
    }

    private fun serialize(card: VCard): String {
        val version = card.version ?: VCardVersion.V3_0
        return Ezvcard.write(card).version(version).prodId(false).go()
    }

    private fun isEmpty(d: ContactData): Boolean =
        d.givenName.isBlank() && d.familyName.isBlank() && d.organization.isBlank() &&
            d.phones.isEmpty() && d.emails.isEmpty()

    private fun toData(card: VCard): ContactData {
        val n = card.structuredName
        var given = n?.given.orEmpty().trim()
        var family = n?.family.orEmpty().trim()
        val org = card.organization?.values?.firstOrNull().orEmpty().trim()
        if (given.isEmpty() && family.isEmpty()) {
            // Cards without N: take FN, unless it only repeats the organization.
            val fn = card.formattedName?.value.orEmpty().trim()
            if (fn.isNotEmpty() && fn != org) {
                val cut = fn.lastIndexOf(' ')
                if (cut > 0) {
                    given = fn.substring(0, cut).trim()
                    family = fn.substring(cut + 1).trim()
                } else {
                    given = fn
                }
            }
        }
        return ContactData(
            uid = card.uid?.value?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            givenName = given,
            familyName = family,
            organization = org,
            phones = card.telephoneNumbers.mapNotNull { t ->
                val value = t.text ?: t.uri?.number
                value?.trim()?.takeIf { it.isNotEmpty() }?.let { LabeledValue(it, phoneType(t)) }
            },
            emails = card.emails.mapNotNull { e ->
                e.value?.trim()?.takeIf { it.isNotEmpty() }?.let { LabeledValue(it, emailType(e)) }
            },
            addresses = card.addresses.map { a ->
                PostalAddress(
                    street = a.streetAddress.orEmpty().trim(),
                    postalCode = a.postalCode.orEmpty().trim(),
                    city = a.locality.orEmpty().trim(),
                    country = a.country.orEmpty().trim(),
                    type = addressType(a),
                )
            }.filterNot { it.isBlank },
            birthday = card.birthday?.let(::birthdayText),
            note = card.notes.firstOrNull()?.value.orEmpty(),
            photo = card.photos.firstOrNull()?.data,
            visibility = card.getExtendedProperty(VISIBILITY)?.value?.trim()?.uppercase()
                ?.takeIf { it == Visibility.VISIBLE || it == Visibility.HIDDEN },
            favorite = card.getExtendedProperty(FAVORITE)?.value?.trim() == FAVORITE_VALUE,
        )
    }

    private fun apply(card: VCard, d: ContactData) {
        card.uid = Uid(d.uid)

        val n = card.structuredName ?: StructuredName().also { card.structuredName = it }
        n.given = d.givenName.trim().ifEmpty { null }
        n.family = d.familyName.trim().ifEmpty { null }
        card.setFormattedName(d.displayName)

        if (d.organization.isBlank()) {
            card.organization = null
        } else if (card.organization?.values?.firstOrNull() != d.organization.trim()) {
            card.setOrganization(d.organization.trim())
        }

        // Unchanged entries keep their original property, including parameters the app does not know.
        val oldPhones = card.telephoneNumbers.toList()
        card.telephoneNumbers.clear()
        for (p in d.phones.filter { it.value.isNotBlank() }) {
            val keep = oldPhones.firstOrNull { (it.text ?: it.uri?.number)?.trim() == p.value.trim() && phoneType(it) == p.type }
            card.addTelephoneNumber(keep ?: Telephone(p.value.trim()).also { t ->
                when (p.type) {
                    ValueType.CELL -> t.types.add(TelephoneType.CELL)
                    ValueType.HOME -> t.types.add(TelephoneType.HOME)
                    ValueType.WORK -> t.types.add(TelephoneType.WORK)
                    else -> t.types.add(TelephoneType.VOICE)
                }
            })
        }

        val oldEmails = card.emails.toList()
        card.emails.clear()
        for (e in d.emails.filter { it.value.isNotBlank() }) {
            val keep = oldEmails.firstOrNull { it.value?.trim() == e.value.trim() && emailType(it) == e.type }
            card.addEmail(keep ?: Email(e.value.trim()).also { m ->
                when (e.type) {
                    ValueType.HOME -> m.types.add(EmailType.HOME)
                    ValueType.WORK -> m.types.add(EmailType.WORK)
                    else -> m.types.add(EmailType.INTERNET)
                }
            })
        }

        val oldAddresses = card.addresses.toList()
        card.addresses.clear()
        for (a in d.addresses.filterNot { it.isBlank }) {
            val keep = oldAddresses.firstOrNull {
                it.streetAddress.orEmpty().trim() == a.street.trim() &&
                    it.postalCode.orEmpty().trim() == a.postalCode.trim() &&
                    it.locality.orEmpty().trim() == a.city.trim() &&
                    it.country.orEmpty().trim() == a.country.trim() &&
                    addressType(it) == a.type
            }
            card.addAddress(keep ?: Address().also { ad ->
                ad.streetAddress = a.street.trim().ifEmpty { null }
                ad.postalCode = a.postalCode.trim().ifEmpty { null }
                ad.locality = a.city.trim().ifEmpty { null }
                ad.country = a.country.trim().ifEmpty { null }
                when (a.type) {
                    ValueType.WORK -> ad.types.add(AddressType.WORK)
                    ValueType.HOME -> ad.types.add(AddressType.HOME)
                }
            })
        }

        val oldBirthday = card.birthday?.let(::birthdayText)
        if (oldBirthday != d.birthday) card.birthday = d.birthday?.let { birthdayProperty(it, card.version) }

        val oldNote = card.notes.firstOrNull()?.value.orEmpty()
        if (oldNote != d.note) {
            card.notes.clear()
            if (d.note.isNotBlank()) card.addNote(d.note)
        }

        card.removeExtendedProperty(VISIBILITY)
        d.visibility?.let { card.addExtendedProperty(VISIBILITY, it) }
        card.removeExtendedProperty(FAVORITE)
        if (d.favorite) card.addExtendedProperty(FAVORITE, FAVORITE_VALUE)

        val oldPhoto = card.photos.firstOrNull()?.data
        if (!(oldPhoto?.contentEquals(d.photo) ?: (d.photo == null))) {
            card.photos.clear()
            d.photo?.let { card.addPhoto(Photo(it, ImageType.JPEG)) }
        }
    }

    private fun phoneType(t: Telephone): String {
        val types = t.types.map { it.value.uppercase() }
        return when {
            "CELL" in types -> ValueType.CELL
            "WORK" in types -> ValueType.WORK
            "HOME" in types -> ValueType.HOME
            else -> ValueType.OTHER
        }
    }

    private fun emailType(e: Email): String {
        val types = e.types.map { it.value.uppercase() }
        return when {
            "WORK" in types -> ValueType.WORK
            "HOME" in types -> ValueType.HOME
            else -> ValueType.OTHER
        }
    }

    private fun addressType(a: Address): String {
        val types = a.types.map { it.value.uppercase() }
        return when {
            "WORK" in types -> ValueType.WORK
            "HOME" in types -> ValueType.HOME
            else -> ValueType.OTHER
        }
    }

    private fun birthdayText(b: Birthday): String? {
        val date: Temporal? = b.date
        if (date != null) {
            val local = runCatching { LocalDate.from(date) }.getOrNull() ?: return null
            // vCard 3.0 has no date without a year; the common convention marks it with year 1604.
            val omitYear = b.getParameter(OMIT_YEAR) != null || local.year == OMIT_YEAR_VALUE
            return if (omitYear) "--%02d-%02d".format(local.monthValue, local.dayOfMonth) else local.toString()
        }
        val partial = b.partialDate ?: return null
        val month = partial.month ?: return null
        val day = partial.date ?: return null
        val year = partial.year
        return if (year != null) "%04d-%02d-%02d".format(year, month, day) else "--%02d-%02d".format(month, day)
    }

    private fun birthdayProperty(text: String, version: VCardVersion?): Birthday? {
        Regex("^--(\\d{2})-(\\d{2})$").matchEntire(text)?.let { m ->
            val month = m.groupValues[1].toInt()
            val day = m.groupValues[2].toInt()
            if (version == VCardVersion.V4_0) {
                return Birthday(PartialDate.builder().month(month).date(day).build())
            }
            return runCatching {
                Birthday(LocalDate.of(OMIT_YEAR_VALUE, month, day)).also { it.setParameter(OMIT_YEAR, OMIT_YEAR_VALUE.toString()) }
            }.getOrNull()
        }
        return runCatching { Birthday(LocalDate.parse(text)) }.getOrNull()
    }

}
