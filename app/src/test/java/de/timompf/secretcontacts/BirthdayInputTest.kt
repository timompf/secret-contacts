package de.timompf.secretcontacts

import de.timompf.secretcontacts.ui.contacts.formatBirthday
import de.timompf.secretcontacts.ui.contacts.parseBirthdayInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirthdayInputTest {
    @Test
    fun parsesGermanDates() {
        assertEquals("1990-05-17", parseBirthdayInput("17.05.1990"))
        assertEquals("1990-05-07", parseBirthdayInput("7.5.1990"))
        assertEquals("--05-17", parseBirthdayInput("17.05."))
        assertNull(parseBirthdayInput("1990-05-17"))
        assertNull(parseBirthdayInput("32.01.2000"))
        assertNull(parseBirthdayInput("morgen"))
    }

    @Test
    fun formatsBackToTheInputForm() {
        assertEquals("17.05.1990", formatBirthday("1990-05-17"))
        assertEquals("17.05.", formatBirthday("--05-17"))
        assertEquals("1990-05-17", parseBirthdayInput(formatBirthday("1990-05-17")))
        assertEquals("--05-17", parseBirthdayInput(formatBirthday("--05-17")))
    }
}
