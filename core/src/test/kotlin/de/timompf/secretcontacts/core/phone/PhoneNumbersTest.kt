package de.timompf.secretcontacts.core.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test
    fun differentSpellingsGiveOneKey() {
        for (raw in listOf("0171 2345678", "+49 171 2345678", "0049171 2345678", "(0171) 234-5678")) {
            assertEquals(raw, "+491712345678", PhoneNumbers.matchKey(raw, "DE"))
        }
    }

    @Test
    fun shortAndSpecialNumbersDoNotCrash() {
        assertEquals("110", PhoneNumbers.matchKey("110", "DE"))
        assertEquals("**21#", PhoneNumbers.matchKey("**21#", "DE"))
        assertEquals("", PhoneNumbers.matchKey("", "DE"))
        assertEquals("", PhoneNumbers.matchKey("unbekannt", "DE"))
        assertNull(PhoneNumbers.normalize("110", "DE"))
    }

    @Test
    fun unknownRegionFallsBack() {
        assertEquals("+491712345678", PhoneNumbers.matchKey("+491712345678", ""))
    }
}
