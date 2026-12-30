package de.timompf.secretcontacts.core.model

import java.text.Normalizer
import java.util.Locale

/** Type labels used for phone numbers, e-mail addresses and postal addresses. */
object ValueType {
    const val CELL = "CELL"
    const val HOME = "HOME"
    const val WORK = "WORK"
    const val OTHER = "OTHER"
}

/** Per-contact override of „visible to other apps“. */
object Visibility {
    const val VISIBLE = "VISIBLE"
    const val HIDDEN = "HIDDEN"

    /** Whether a contact may be copied into the Android contact store. */
    fun effective(contactVisibility: String?, bookVisible: Boolean): Boolean = when (contactVisibility) {
        VISIBLE -> true
        HIDDEN -> false
        else -> bookVisible
    }

    /**
     * Override for a contact made of several [members], each with its own override and the visibility of its book. The
     * first one names the book the result goes to. When one of them was hidden, the result is hidden as well.
     */
    fun merged(members: List<Pair<String?, Boolean>>): String? {
        val (kept, bookVisible) = members.first()
        return when {
            members.all { (own, book) -> effective(own, book) } -> kept
            bookVisible || members.any { (own, _) -> own == HIDDEN } -> HIDDEN
            else -> null
        }
    }
}

data class LabeledValue(val value: String, val type: String = ValueType.OTHER)

data class PostalAddress(
    val street: String = "",
    val postalCode: String = "",
    val city: String = "",
    val country: String = "",
    val type: String = ValueType.HOME,
) {
    val isBlank: Boolean get() = street.isBlank() && postalCode.isBlank() && city.isBlank() && country.isBlank()

    fun formatted(): String = listOf(
        street.trim(),
        listOf(postalCode.trim(), city.trim()).filter { it.isNotEmpty() }.joinToString(" "),
        country.trim(),
    ).filter { it.isNotEmpty() }.joinToString("\n")
}

/** The fields of a contact that the app knows and edits. Everything else stays in the vCard. */
data class ContactData(
    val uid: String,
    val givenName: String = "",
    val familyName: String = "",
    val organization: String = "",
    val phones: List<LabeledValue> = emptyList(),
    val emails: List<LabeledValue> = emptyList(),
    val addresses: List<PostalAddress> = emptyList(),
    /** ISO date `YYYY-MM-DD`, or `--MM-DD` when the year is unknown. */
    val birthday: String? = null,
    val note: String = "",
    val photo: ByteArray? = null,
    /** Override of the book's visibility for other apps: [Visibility.VISIBLE], [Visibility.HIDDEN] or null (like the book). */
    val visibility: String? = null,
    /** Favorites stand at the top of their book. */
    val favorite: Boolean = false,
) {
    val displayName: String
        get() {
            val name = listOf(givenName.trim(), familyName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
            return when {
                name.isNotEmpty() -> name
                organization.isNotBlank() -> organization.trim()
                phones.any { it.value.isNotBlank() } -> phones.first { it.value.isNotBlank() }.value.trim()
                emails.any { it.value.isNotBlank() } -> emails.first { it.value.isNotBlank() }.value.trim()
                else -> NO_NAME
            }
        }

    /** Lower-case key without accents, so that „Ärzte“ sorts next to „Arzt“. */
    val sortKey: String
        get() {
            val base = listOf(familyName.trim(), givenName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
                .ifEmpty { displayName }
            return Normalizer.normalize(base, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase(Locale.ROOT)
        }

    /** Like [sortKey], but first name first. */
    val sortKeyGiven: String
        get() {
            val base = listOf(givenName.trim(), familyName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
                .ifEmpty { displayName }
            return Normalizer.normalize(base, Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .lowercase(Locale.ROOT)
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ContactData) return false
        return uid == other.uid && givenName == other.givenName && familyName == other.familyName &&
            organization == other.organization && phones == other.phones && emails == other.emails &&
            addresses == other.addresses && birthday == other.birthday && note == other.note &&
            visibility == other.visibility && favorite == other.favorite &&
            (photo?.contentEquals(other.photo) ?: (other.photo == null))
    }

    override fun hashCode(): Int {
        var result = uid.hashCode()
        result = 31 * result + givenName.hashCode()
        result = 31 * result + familyName.hashCode()
        result = 31 * result + organization.hashCode()
        result = 31 * result + phones.hashCode()
        result = 31 * result + emails.hashCode()
        result = 31 * result + addresses.hashCode()
        result = 31 * result + (birthday?.hashCode() ?: 0)
        result = 31 * result + note.hashCode()
        result = 31 * result + (visibility?.hashCode() ?: 0)
        result = 31 * result + favorite.hashCode()
        result = 31 * result + (photo?.contentHashCode() ?: 0)
        return result
    }

    companion object {
        const val NO_NAME = "Ohne Name"
    }
}
