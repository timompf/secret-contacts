package de.timompf.secretcontacts.core.importer

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.core.vcard.ParsedCard
import de.timompf.secretcontacts.core.vcard.VCardMapper

data class ImportPlan(val toCreate: List<ParsedCard>, val skippedDuplicates: Int, val failed: Int)

/** Decides which entries of a `.vcf` file become new contacts of a book. */
object VcfImporter {

    fun plan(vcf: String, existing: List<ContactData>, region: String = "DE"): ImportPlan {
        val parsed = VCardMapper.parseAll(vcf.removePrefix("\uFEFF"))
        val uids = existing.mapTo(HashSet()) { it.uid }
        val fingerprints = existing.mapTo(HashSet()) { fingerprint(it, region) }
        val create = ArrayList<ParsedCard>()
        var skipped = 0
        for (card in parsed.contacts) {
            val print = fingerprint(card.data, region)
            if (card.data.uid in uids || print in fingerprints) {
                skipped++
            } else {
                uids += card.data.uid
                fingerprints += print
                create += card
            }
        }
        return ImportPlan(create, skipped, parsed.failed)
    }

    private fun fingerprint(c: ContactData, region: String): String {
        val phones = c.phones.map { PhoneNumbers.matchKey(it.value, region) }.filter { it.isNotEmpty() }.toSortedSet()
        val emails = if (phones.isEmpty()) c.emails.map { it.value.trim().lowercase() }.toSortedSet() else emptySet()
        return c.displayName.trim().lowercase() + "|" + phones.joinToString(",") + "|" + emails.joinToString(",")
    }
}
