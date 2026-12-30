package de.timompf.secretcontacts.core.duplicates

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.vcard.VCardMapper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactMergerTest {
    private fun card(uid: String, vararg lines: String) =
        "BEGIN:VCARD\r\nVERSION:3.0\r\nUID:$uid\r\n" + lines.joinToString("") { it + "\r\n" } + "END:VCARD\r\n"

    @Test
    fun keepsEveryValueOnce() {
        val a = ContactData(
            "a", "Anna", "Albers",
            phones = listOf(LabeledValue("0171 1111111", ValueType.CELL)),
            emails = listOf(LabeledValue("anna@example.org")),
            addresses = listOf(PostalAddress("Weg 1", "50667", "Köln")),
            note = "Mag Tee",
        )
        val b = ContactData(
            "b", "Anna", "",
            phones = listOf(LabeledValue("+49 171 1111111"), LabeledValue("030 5550188", ValueType.WORK)),
            emails = listOf(LabeledValue("ANNA@example.org"), LabeledValue("a@work.example")),
            addresses = listOf(PostalAddress("weg 1", "50667", "Köln", type = ValueType.WORK), PostalAddress("Allee 2")),
            birthday = "1980-01-02",
            note = "Mag Tee",
            favorite = true,
        )
        val merged = ContactMerger.merge(listOf(a, b), nameFrom = 0, region = "DE")
        assertEquals("Anna Albers", merged.displayName)
        assertEquals(listOf("0171 1111111", "030 5550188"), merged.phones.map { it.value })
        assertEquals(listOf("anna@example.org", "a@work.example"), merged.emails.map { it.value })
        assertEquals(listOf("Weg 1", "Allee 2"), merged.addresses.map { it.street })
        assertEquals("1980-01-02", merged.birthday)
        assertEquals("Mag Tee", merged.note)
        assertTrue(merged.favorite)
    }

    @Test
    fun whatHasNoPlaceGoesIntoTheNote() {
        val a = ContactData("a", "Anna", "Albers", organization = "Firma A", birthday = "1980-01-02", note = "Eins")
        val b = ContactData("b", "Anna", "Berg", organization = "Firma B", birthday = "1981-01-02", note = "Zwei")
        val merged = ContactMerger.merge(listOf(a, b), nameFrom = 1, region = "DE")
        assertEquals("Anna Berg", merged.displayName)
        assertEquals("Firma A", merged.organization)
        assertEquals("1980-01-02", merged.birthday)
        assertEquals("Eins\nZwei\nWeiterer Name: Anna Albers\nWeitere Firma: Firma B\nWeiterer Geburtstag: 02.01.1981", merged.note)
    }

    @Test
    fun aYearCompletesABirthdayWithoutOne() {
        val merged = ContactMerger.merge(listOf(ContactData("a", "A", birthday = "--01-02"), ContactData("b", "A", birthday = "1980-01-02")), 0, "DE")
        assertEquals("1980-01-02", merged.birthday)
        assertEquals("", merged.note)
    }

    @Test
    fun aShorterNameIsNotWorthANote() {
        val merged = ContactMerger.merge(listOf(ContactData("a", "Anna"), ContactData("b", "Anna", "Albers")), 1, "DE")
        assertEquals("Anna Albers", merged.displayName)
        assertEquals("", merged.note)
    }

    @Test
    fun takesThePhotoThatExists() {
        val photo = byteArrayOf(1, 2, 3)
        assertArrayEquals(photo, ContactMerger.merge(listOf(ContactData("a", "A"), ContactData("b", "A", photo = photo)), 0, "DE").photo)
    }

    @Test
    fun cardKeepsUnknownPropertiesOfAll() {
        val a = card("a", "N:Albers;Anna;;Dr.;", "FN:Anna Albers", "TEL;TYPE=CELL:0171 1111111", "URL:https://a.example", "X-CUSTOM:eins", "CATEGORIES:Freunde")
        val b = card("b", "N:Albers;Anna;;;", "FN:Anna Albers", "TEL;TYPE=WORK:030 5550188", "URL:https://b.example", "X-CUSTOM:zwei", "NICKNAME:Anni", "CATEGORIES:Freunde", "NOTE:Hallo", "NOTE:Zweite Notiz")
        val data = ContactMerger.merge(listOf(a, b).map(VCardMapper::parse), 0, "DE").copy(uid = "neu")
        val merged = VCardMapper.merge(data, a, listOf(b))
        for (part in listOf("UID:neu", "Dr.", "https://a.example", "https://b.example", "X-CUSTOM:eins", "X-CUSTOM:zwei", "Anni", "Zweite Notiz")) {
            assertTrue("$part fehlt:\n$merged", part in merged)
        }
        assertEquals(1, Regex("CATEGORIES").findAll(merged).count())
        assertEquals(1, Regex("UID:").findAll(merged).count())
        assertEquals(data, VCardMapper.parse(merged))
    }

    @Test
    fun customLabelsStayWithTheirValue() {
        val a = card("a", "N:Albers;Anna;;;", "FN:Anna Albers", "item1.TEL:0171 1111111", "item1.X-ABLabel:Garten")
        val b = card("b", "N:Albers;Anna;;;", "FN:Anna Albers", "item1.TEL:030 5550188", "item1.X-ABLabel:Boot", "item2.TEL:0171 1111111", "item2.X-ABLabel:Doppelt")
        val data = ContactMerger.merge(listOf(a, b).map(VCardMapper::parse), 0, "DE")
        val lines = VCardMapper.merge(data, a, listOf(b)).lines()
        fun labelOf(number: String): String? {
            val group = lines.single { "TEL" in it && number in it }.substringBefore('.')
            return lines.singleOrNull { it.startsWith("$group.X-ABLabel", ignoreCase = true) }?.substringAfter(':')
        }
        assertEquals("Garten", labelOf("0171 1111111"))
        assertEquals("Boot", labelOf("030 5550188"))
        assertFalse(lines.any { "Doppelt" in it })
    }

    @Test
    fun ownSettingsOfTheOthersAreNotCopied() {
        val a = card("a", "N:Albers;Anna;;;", "FN:Anna Albers")
        val b = card("b", "N:Albers;Anna;;;", "FN:Anna Albers", "${VCardMapper.VISIBILITY}:VISIBLE")
        val data = ContactMerger.merge(listOf(a, b).map(VCardMapper::parse), 0, "DE").copy(visibility = Visibility.HIDDEN)
        assertEquals(Visibility.HIDDEN, VCardMapper.parse(VCardMapper.merge(data, a, listOf(b))).visibility)
    }

    @Test
    fun mergingNeverMakesAHiddenContactVisible() {
        val overrides = listOf(null, Visibility.VISIBLE, Visibility.HIDDEN)
        val members = overrides.flatMap { o -> listOf(o to true, o to false) }
        for (kept in members) for (other in members) {
            val result = Visibility.merged(listOf(kept, other))
            val anyHidden = listOf(kept, other).any { (o, book) -> !Visibility.effective(o, book) }
            assertEquals("$kept + $other", !anyHidden, Visibility.effective(result, kept.second))
        }
        // Like the book, as long as that is enough.
        assertNull(Visibility.merged(listOf(null to false, null to true)))
        // A contact hidden on purpose stays hidden when the book is shown later.
        assertEquals(Visibility.HIDDEN, Visibility.merged(listOf(null to false, Visibility.HIDDEN to true)))
    }
}
