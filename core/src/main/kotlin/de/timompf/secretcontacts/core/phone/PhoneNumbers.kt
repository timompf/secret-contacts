package de.timompf.secretcontacts.core.phone

import com.google.i18n.phonenumbers.PhoneNumberUtil

/** Brings differently written phone numbers into one comparable form. */
object PhoneNumbers {
    private val util: PhoneNumberUtil get() = PhoneNumberUtil.getInstance()

    /** E.164 form (`+491712345678`) or null when [raw] is not a valid number for [region]. */
    fun normalize(raw: String, region: String): String? {
        if (raw.isBlank()) return null
        return try {
            val parsed = util.parse(raw, region.uppercase().ifEmpty { "DE" })
            if (util.isValidNumber(parsed)) util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164) else null
        } catch (e: Exception) {
            null
        }
    }

    /** Key for comparing numbers: E.164 when valid, otherwise only the dialable characters. */
    fun matchKey(raw: String, region: String): String =
        normalize(raw, region) ?: raw.filter { it.isDigit() || it == '*' || it == '#' }

    /** Readable form for display, falls back to the input. */
    fun pretty(raw: String, region: String): String = try {
        val parsed = util.parse(raw, region.uppercase().ifEmpty { "DE" })
        if (util.isValidNumber(parsed)) util.format(parsed, PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL) else raw
    } catch (e: Exception) {
        raw
    }
}
