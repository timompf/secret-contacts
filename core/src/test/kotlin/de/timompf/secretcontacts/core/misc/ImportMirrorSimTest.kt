package de.timompf.secretcontacts.core.misc

import de.timompf.secretcontacts.core.importer.VcfImporter
import de.timompf.secretcontacts.core.mirror.MirrorPlanner
import de.timompf.secretcontacts.core.mirror.MirrorSource
import de.timompf.secretcontacts.core.sim.SimResolver
import de.timompf.secretcontacts.core.vcard
import de.timompf.secretcontacts.core.vcard.VCardMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportMirrorSimTest {

    @Test
    fun importSkipsDuplicatesAndCountsBrokenEntries() {
        val existing = listOf(
            VCardMapper.parse(vcard("u1", "Anna", "A", "+49 171 1111111")),
            VCardMapper.parse(vcard("u2", "Bert", "B", "030 222")),
        )
        val file = "\uFEFF" +
            vcard("u1", "Anna", "Anders", "1") +                      // same UID
            vcard("other", "Anna", "A", "0171 1111111") +             // same name and number, other spelling
            vcard("u3", "Cleo", "C", "0171 3333333") +
            vcard("u4", "Cleo", "C", "0171 3333333") +                // duplicate inside the file
            "BEGIN:VCARD\r\nVERSION:3.0\r\nNOTE:leer\r\nEND:VCARD\r\n" +
            vcard("u5", "Dora", "D", "0171 5555555").replace("\r\n", "\n")
        val plan = VcfImporter.plan(file, existing)
        assertEquals(listOf("u3", "u5"), plan.toCreate.map { it.data.uid })
        assertEquals(3, plan.skippedDuplicates)
        assertEquals(1, plan.failed)
    }

    @Test
    fun importHandlesLargeFiles() {
        val file = buildString { repeat(3000) { append(vcard("big$it", "Vorname$it", "Nachname", "0171 %07d".format(it))) } }
        assertEquals(3000, VcfImporter.plan(file, emptyList()).toCreate.size)
    }

    @Test
    fun importOfGarbageGivesEmptyPlan() {
        val plan = VcfImporter.plan("das ist keine vcf datei", emptyList())
        assertTrue(plan.toCreate.isEmpty())
    }

    @Test
    fun mirrorNeverContainsHiddenContacts() {
        val sources = listOf(
            MirrorSource("1:a", visible = true, hash = "h1"),
            MirrorSource("1:b", visible = true, hash = "h2-neu"),
            MirrorSource("2:geheim", visible = false, hash = "h3"),
            MirrorSource("2:warSichtbar", visible = false, hash = "h4"),
        )
        val mirrored = mapOf("1:b" to "h2", "2:warSichtbar" to "h4", "1:weg" to "h5")
        val plan = MirrorPlanner.plan(sources, mirrored)
        assertEquals(listOf("1:a"), plan.insert)
        assertEquals(listOf("1:b"), plan.update)
        assertEquals(setOf("2:warSichtbar", "1:weg"), plan.delete.toSet())
        assertTrue((plan.insert + plan.update).none { it.startsWith("2:") })
    }

    @Test
    fun mirrorIsStableWhenNothingChanged() {
        val plan = MirrorPlanner.plan(listOf(MirrorSource("1:a", true, "h")), mapOf("1:a" to "h"))
        assertTrue(plan.isEmpty)
    }

    @Test
    fun simResolution() {
        val sims = listOf("sim1", "sim2")
        assertEquals("sim2", SimResolver.resolve(null, "sim2", "sim1", sims))
        assertEquals("sim1", SimResolver.resolve(null, null, "sim1", sims))
        assertNull(SimResolver.resolve(null, null, null, sims))
        assertNull(SimResolver.resolve(null, "entfernt", "sim1", sims))
        assertEquals("sim1", SimResolver.resolve(null, null, null, listOf("sim1")))
        assertNull(SimResolver.resolve(null, "sim1", null, emptyList()))
    }

    @Test
    fun numberSimWinsOverContactAndBook() {
        val sims = listOf("sim1", "sim2")
        assertEquals("sim2", SimResolver.resolve("sim2", "sim1", "sim1", sims))
        assertEquals("sim1", SimResolver.resolve("", "sim1", "sim2", sims))
        assertNull(SimResolver.resolve("entfernt", "sim1", "sim1", sims))
        assertEquals("sim1", SimResolver.resolve("entfernt", null, null, listOf("sim1")))
    }
}
