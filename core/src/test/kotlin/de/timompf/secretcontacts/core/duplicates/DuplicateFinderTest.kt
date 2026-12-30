package de.timompf.secretcontacts.core.duplicates

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateFinderTest {
    private var nextId = 1L

    private fun contact(
        given: String = "",
        family: String = "",
        phone: String? = null,
        email: String? = null,
        organization: String = "",
        birthday: String? = null,
        uid: String = "u$nextId",
    ) = DuplicateFinder.keys(
        nextId++,
        ContactData(
            uid = uid,
            givenName = given,
            familyName = family,
            organization = organization,
            phones = listOfNotNull(phone?.let { LabeledValue(it) }),
            emails = listOfNotNull(email?.let { LabeledValue(it) }),
            birthday = birthday,
        ),
        "DE",
    )

    private fun groups(vararg contacts: DuplicateKeys, dismissed: Set<String> = emptySet()) =
        DuplicateFinder.groups(contacts.toList(), dismissed)

    @Test
    fun sameNameAndNumberIsCertainInAnySpelling() {
        val group = groups(
            contact("Jürgen", "Müller", "0171 1111111"),
            contact("Müller", "juergen", "+49 171/1111111"),
            contact("Dr. Jurgen", "MÜLLER", "0049171 1111111"),
        ).single()
        assertEquals(listOf(1L, 2L, 3L), group.ids)
        assertTrue(group.certain)
        assertEquals(setOf(DuplicateReason.NAME, DuplicateReason.NUMBER), group.reasons)
    }

    @Test
    fun partOfTheNameOrNoNameWithTheSameAddressIsCertain() {
        assertTrue(groups(contact("Anna", phone = "0171 1111111"), contact("Anna", "Albers", "0171 1111111")).single().certain)
        val noName = groups(contact(email = "Anna@Example.org"), contact("Anna", "Albers", email = "anna@example.org ")).single()
        assertTrue(noName.certain)
        assertEquals(setOf(DuplicateReason.EMAIL), noName.reasons)
    }

    @Test
    fun onlyTheNameIsAMaybe() {
        val group = groups(contact("Anna", "Albers", "0171 1111111"), contact("Anna", "Albers", "0171 2222222")).single()
        assertEquals(false, group.certain)
        assertEquals(setOf(DuplicateReason.NAME), group.reasons)
    }

    @Test
    fun differentBirthdaysTellPeopleWithTheSameNameApart() {
        assertTrue(groups(contact("Anna", "Albers", birthday = "1980-01-02"), contact("Anna", "Albers", birthday = "1990-01-02")).isEmpty())
        // The same day without a year is no contradiction.
        assertEquals(1, groups(contact("Anna", "Albers", birthday = "1980-01-02"), contact("Anna", "Albers", birthday = "--01-02")).size)
    }

    @Test
    fun differentPeopleWithoutAnythingInCommonAreNoDuplicates() {
        assertTrue(groups(contact("Anna", "Albers", "0171 1111111"), contact("Anna", "Berg", "0171 2222222"), contact(), contact()).isEmpty())
    }

    @Test
    fun familyWithOneLandlineIsAMaybeAndDoesNotSwallowARealDuplicate() {
        val family = groups(contact("Anna", "Albers", "030 5550188"), contact("Jonas", "Albers", "030 5550188")).single()
        assertEquals(false, family.certain)
        assertEquals(setOf(DuplicateReason.NUMBER), family.reasons)

        nextId = 1
        val found = groups(
            contact("Anna", "Albers", "030 5550188"),
            contact("Anna", "Albers", "030 5550188"),
            contact("Jonas", "Albers", "030 5550188"),
        )
        assertEquals(listOf(listOf(1L, 2L)), found.map { it.ids })
        assertTrue(found.single().certain)
    }

    @Test
    fun shortNumbersDoNotCount() {
        assertTrue(groups(contact("Notruf", phone = "112"), contact("Euronotruf", phone = "112")).isEmpty())
    }

    @Test
    fun companiesAreComparedByTheirName() {
        assertTrue(groups(contact(organization = "Stadtwerke Köln", phone = "0221 5550100"), contact(organization = "Stadtwerke Koeln", phone = "0221 5550100")).single().certain)
    }

    @Test
    fun namesInOtherScriptsAreKept() {
        assertTrue(groups(contact("Анна"), contact("Борис")).isEmpty())
        assertEquals(1, groups(contact("Анна"), contact("анна")).size)
    }

    @Test
    fun dismissedPairsStayAwayUntilSomethingNewJoins() {
        val a = contact("Anna", "Albers", "0171 1111111", uid = "same")
        val b = contact("Anna", "Albers", "0171 1111111", uid = "same")
        val dismissed = setOf(DuplicateFinder.pairKey("same", "same"))
        assertTrue(groups(a, b, dismissed = dismissed).isEmpty())
        val c = contact("Anna", "Albers", "0171 1111111")
        assertEquals(listOf(1L, 2L, 3L), groups(a, b, c, dismissed = dismissed).single().ids)
        assertEquals(DuplicateFinder.pairKey("x", "y"), DuplicateFinder.pairKey("y", "x"))
    }

    @Test
    fun certainGroupsComeFirst() {
        val found = groups(contact("Anna"), contact("Anna"), contact("Zoe", phone = "0171 1111111"), contact("Zoe", phone = "0171 1111111"))
        assertEquals(listOf(true, false), found.map { it.certain })
    }

    @Test
    fun matchesPutCertainOnesFirst() {
        val others = listOf(contact("Anna", "Albers"), contact("Bert", "Berg"), contact("Anna", "Albers", "0171 1111111"))
        val matches = DuplicateFinder.matches(contact("Anna", "Albers", "+491711111111"), others)
        assertEquals(listOf(3L to true, 1L to false), matches.map { it.id to it.certain })
    }

    @Test
    fun largeBooksAreFast() {
        val contacts = List(5000) { contact("Vorname$it", "Nachname${it % 4000}", if (it < 400) "030 5550100" else "0171 %07d".format(it % 4500)) }
        val start = System.nanoTime()
        DuplicateFinder.groups(contacts, emptySet())
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("$ms ms", ms < 1500)
    }
}
