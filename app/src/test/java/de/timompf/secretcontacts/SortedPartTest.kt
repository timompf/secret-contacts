package de.timompf.secretcontacts

import de.timompf.secretcontacts.ui.common.sortedPartStart
import org.junit.Assert.assertEquals
import org.junit.Test

class SortedPartTest {
    private fun part(name: String, key: String) = name.substring(sortedPartStart(name, key))

    @Test
    fun findsLastName() {
        assertEquals("Hartmann", part("Sophie Hartmann", "hartmann sophie"))
        assertEquals("Böhm", part("Felix Böhm", "bohm felix"))
        assertEquals("von der Heide", part("Anna Maria von der Heide", "von der heide anna maria"))
    }

    @Test
    fun wholeNameWhenThereIsOnlyOnePart() {
        assertEquals("Café Morgenrot", part("Café Morgenrot", "cafe morgenrot"))
        assertEquals("Sophie", part("Sophie", "sophie"))
    }

    @Test
    fun nothingWhenNameAndKeyDoNotMatch() {
        assertEquals("", part("Sophie Hartmann", "arbeit"))
    }
}
