package de.timompf.secretcontacts.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class WorldSplitTest {
    private val hidden = listOf(false, true, true)
    private fun at(position: Float) = WorldSplit.at(position, hidden.size) { hidden[it] }

    @Test
    fun `a page at rest fills the screen`() {
        assertEquals(WorldSplit.whole(false), at(0f))
        assertEquals(WorldSplit.whole(true), at(1f))
        assertEquals(WorldSplit.whole(true), at(2f))
    }

    @Test
    fun `between two worlds the edge follows the page`() {
        assertEquals(WorldSplit(startHidden = false, endHidden = true, edge = 0.75f), at(0.25f))
        assertEquals(false, at(0.25f).hidden)
        assertEquals(true, at(0.75f).hidden)
    }

    @Test
    fun `pages of the same world are not split`() = assertEquals(WorldSplit.whole(true), at(1.5f))

    @Test
    fun `positions outside the pages and no pages at all are safe`() {
        assertEquals(WorldSplit.whole(false), at(-0.5f))
        assertEquals(WorldSplit.whole(true), at(9f))
        assertEquals(WorldSplit.whole(false), WorldSplit.at(0f, 0) { true })
    }
}
