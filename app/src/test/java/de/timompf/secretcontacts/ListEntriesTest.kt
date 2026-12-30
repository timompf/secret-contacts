package de.timompf.secretcontacts

import de.timompf.secretcontacts.data.db.ContactRow
import de.timompf.secretcontacts.ui.contacts.listEntries
import org.junit.Assert.assertEquals
import org.junit.Test

class ListEntriesTest {
    private fun row(id: Long, name: String, favorite: Boolean = false) =
        ContactRow(id, 1, name, name.lowercase(), "", "", null, name.lowercase(), favorite)

    private val rows = listOf(row(1, "Albers"), row(2, "Arndt", true), row(3, "Böhm"), row(4, "Zander", true))

    @Test
    fun favoritesStandOnTopWithoutLetters() {
        val entries = listEntries(rows, "LAST", favoritesFirst = true)
        assertEquals(listOf(2L, 4L, 1L, 3L), entries.map { it.row.id })
        assertEquals(listOf("", "", "A", "B"), entries.map { it.letter })
    }

    @Test
    fun favoritesFollowTheChosenOrder() {
        assertEquals(listOf(4L, 2L, 3L, 1L), listEntries(rows, "RECENT", favoritesFirst = true).map { it.row.id })
    }

    @Test
    fun searchKeepsThePlainOrder() {
        assertEquals(listOf(1L, 2L, 3L, 4L), listEntries(rows, "LAST").map { it.row.id })
    }
}
