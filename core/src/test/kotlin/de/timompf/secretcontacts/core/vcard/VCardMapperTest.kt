package de.timompf.secretcontacts.core.vcard

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import org.junit.Assert.assertNull
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VCardMapperTest {

    private val full = ContactData(
        uid = "uid-1",
        givenName = "Anna",
        familyName = "Beispiel",
        organization = "Muster GmbH",
        phones = listOf(LabeledValue("+49 171 2345678", ValueType.CELL), LabeledValue("030 123456", ValueType.WORK)),
        emails = listOf(LabeledValue("anna@example.org", ValueType.HOME)),
        addresses = listOf(PostalAddress("Hauptstr. 1", "10115", "Berlin", "Deutschland", ValueType.HOME)),
        birthday = "1990-05-17",
        note = "Zeile 1\nZeile 2; mit, Sonderzeichen",
        photo = byteArrayOf(1, 2, 3, 4),
    )

    @Test
    fun roundTripKeepsAllFields() {
        val text = VCardMapper.write(full, null)
        assertTrue(text.contains("VERSION:3.0"))
        val back = VCardMapper.parse(text)
        assertEquals(full, back)
        assertArrayEquals(full.photo, back.photo)
    }

    @Test
    fun birthdayWithoutYearSurvives() {
        val d = full.copy(birthday = "--05-17", photo = null)
        assertEquals("--05-17", VCardMapper.parse(VCardMapper.write(d, null)).birthday)
    }

    @Test
    fun displayNameFallsBack() {
        assertEquals("Anna Beispiel", full.displayName)
        assertEquals("Muster GmbH", ContactData("u", organization = "Muster GmbH").displayName)
        assertEquals("0171 1", ContactData("u", phones = listOf(LabeledValue("0171 1"))).displayName)
        assertEquals("Ohne Name", ContactData("u").displayName)
    }

    @Test
    fun cardWithOnlyOrganizationIsUsable() {
        val d = VCardMapper.parse("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Praxis Dr. Muster\r\nORG:Praxis Dr. Muster\r\nTEL:030 1\r\nEND:VCARD\r\n")
        assertEquals("Praxis Dr. Muster", d.displayName)
        assertEquals("", d.givenName)
    }

    @Test
    fun cardWithOnlyFormattedNameGetsAName() {
        val d = VCardMapper.parse("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:Anna Maria Beispiel\r\nEND:VCARD\r\n")
        assertEquals("Anna Maria", d.givenName)
        assertEquals("Beispiel", d.familyName)
    }

    @Test
    fun missingUidIsGenerated() {
        val text = "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Beispiel;Anna;;;\r\nFN:Anna Beispiel\r\nEND:VCARD\r\n"
        val a = VCardMapper.parse(text)
        assertTrue(a.uid.isNotBlank())
        assertNotEquals(a.uid, VCardMapper.parse(text).uid)
    }

    @Test
    fun editKeepsUnknownPropertiesAndVersion() {
        val original = "BEGIN:VCARD\r\nVERSION:4.0\r\nUID:abc\r\nN:Beispiel;Anna;;;\r\nFN:Anna Beispiel\r\n" +
            "TEL;TYPE=cell;PREF=1:+491712345678\r\nCATEGORIES:Familie,Verein\r\nX-CUSTOM:1\r\nEND:VCARD\r\n"
        val data = VCardMapper.parse(original)
        assertEquals(ValueType.CELL, data.phones.single().type)
        val edited = VCardMapper.write(data.copy(givenName = "Anne", note = "neu"), original)
        assertTrue(edited.contains("VERSION:4.0"))
        assertTrue(edited.contains("X-CUSTOM:1"))
        assertTrue(edited.contains("CATEGORIES:Familie,Verein"))
        assertTrue(edited.contains("PREF=1"))
        assertTrue(edited.contains("FN:Anne Beispiel"))
        assertEquals("abc", VCardMapper.parse(edited).uid)
        assertEquals("neu", VCardMapper.parse(edited).note)
    }

    @Test
    fun parseAllCountsBrokenEntriesAndHandlesLineEndings() {
        val good = "BEGIN:VCARD\nVERSION:3.0\nN:A;B;;;\nFN:B A\nTEL:1\nEND:VCARD\n"
        val empty = "BEGIN:VCARD\r\nVERSION:3.0\r\nNOTE:nur Notiz\r\nEND:VCARD\r\n"
        val result = VCardMapper.parseAll(good + empty + good.replace("\n", "\r\n"))
        assertEquals(2, result.contacts.size)
        assertEquals(1, result.failed)
        assertTrue(result.contacts.all { it.vcard.contains("UID:") })
    }

    @Test
    fun visibilityOverrideIsStoredInTheCardAndCanBeCleared() {
        val hidden = VCardMapper.write(full.copy(visibility = Visibility.HIDDEN, photo = null), null)
        assertTrue(hidden.contains("X-SECRETCONTACTS-VISIBILITY:HIDDEN"))
        val parsed = VCardMapper.parse(hidden)
        assertEquals(Visibility.HIDDEN, parsed.visibility)
        val cleared = VCardMapper.write(parsed.copy(visibility = null), hidden)
        assertTrue(!cleared.contains("X-SECRETCONTACTS-VISIBILITY"))
        assertNull(VCardMapper.parse(cleared).visibility)
        assertNull(VCardMapper.parse(hidden.replace("VISIBILITY:HIDDEN", "VISIBILITY:quatsch")).visibility)
    }

    @Test
    fun favoriteIsStoredInTheCardAndCanBeCleared() {
        val original = VCardMapper.write(full.copy(photo = null), null)
        assertTrue(!original.contains("X-SECRETCONTACTS-FAVORITE"))
        val starred = VCardMapper.write(VCardMapper.parse(original).copy(favorite = true), original)
        assertTrue(starred.contains("X-SECRETCONTACTS-FAVORITE:1"))
        val parsed = VCardMapper.parse(starred)
        assertTrue(parsed.favorite)
        assertEquals(VCardMapper.parse(original), VCardMapper.parse(VCardMapper.write(parsed.copy(favorite = false), starred)))
    }

    @Test
    fun effectiveVisibilityPrefersTheContact() {
        assertTrue(Visibility.effective(Visibility.VISIBLE, bookVisible = false))
        assertTrue(!Visibility.effective(Visibility.HIDDEN, bookVisible = true))
        assertTrue(Visibility.effective(null, bookVisible = true))
        assertTrue(!Visibility.effective(null, bookVisible = false))
    }

    @Test
    fun sortKeyGivenPutsFirstNameFirst() {
        assertEquals("anna arzte", ContactData("u", givenName = "Anna", familyName = "Ärzte").sortKeyGiven)
        assertEquals("muster gmbh", ContactData("u", organization = "Muster GmbH").sortKeyGiven)
    }

    @Test
    fun sortKeyIgnoresAccentsAndCase() {
        assertEquals("arzte anna", ContactData("u", givenName = "Anna", familyName = "Ärzte").sortKey)
    }
}
