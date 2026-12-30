package de.timompf.secretcontacts.core.duplicates

import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import java.text.Normalizer
import java.util.Locale

/** What contacts have in common. */
enum class DuplicateReason { NAME, NUMBER, EMAIL }

/** The comparable parts of a contact. */
data class DuplicateKeys(
    val id: Long,
    val uid: String,
    /** Words of the name in alphabetical order, or of the organization when there is no name. */
    val name: List<String>,
    val numbers: Set<String>,
    val emails: Set<String>,
    val birthday: String?,
)

/** Contacts that may be the same person. [certain] when the names fit and a number or e-mail address is shared. */
data class DuplicateGroup(val ids: List<Long>, val certain: Boolean, val reasons: Set<DuplicateReason>)

data class DuplicateMatch(val id: Long, val certain: Boolean, val reasons: Set<DuplicateReason>)

/** Finds contacts that exist more than once. It only suggests, nothing is changed here. */
object DuplicateFinder {
    /** Shorter numbers, like emergency or voice mail numbers, say nothing about a person. */
    private const val MIN_NUMBER_LENGTH = 5
    private val TITLES = setOf("dr", "prof", "herr", "frau")

    fun keys(id: Long, data: ContactData, region: String): DuplicateKeys = DuplicateKeys(
        id = id,
        uid = data.uid,
        name = words("${data.givenName} ${data.familyName}").ifEmpty { words(data.organization) },
        numbers = data.phones.map { PhoneNumbers.matchKey(it.value, region) }.filterTo(HashSet()) { it.length >= MIN_NUMBER_LENGTH },
        emails = data.emails.map { emailKey(it.value) }.filterTo(HashSet()) { it.isNotEmpty() },
        birthday = data.birthday,
    )

    fun emailKey(email: String): String = email.trim().lowercase(Locale.ROOT)

    /** Remembers that two contacts are not the same. UIDs survive the sync and never contain a line break. */
    fun pairKey(a: String, b: String): String = if (a <= b) "$a\n$b" else "$b\n$a"

    /** Every contact is in one group at most. Certain groups come first. */
    fun groups(contacts: List<DuplicateKeys>, dismissed: Set<String>): List<DuplicateGroup> {
        val sets = Sets(contacts.size)
        val certain = Sets(contacts.size)
        val links = ArrayList<Pair<Int, Set<DuplicateReason>>>()

        fun link(a: Int, b: Int, accept: (DuplicateMatch) -> Boolean) {
            val match = compare(contacts[a], contacts[b])?.takeIf(accept) ?: return
            if (dismissed.isNotEmpty() && pairKey(contacts[a].uid, contacts[b].uid) in dismissed) return
            sets.join(a, b)
            if (match.certain) certain.join(a, b)
            links += a to match.reasons
        }

        val indices = contacts.indices.toList()
        val byContactKey = HashMap<String, MutableList<Int>>()
        for (i in indices) for (key in contacts[i].numbers + contacts[i].emails) byContactKey.getOrPut(key) { ArrayList() } += i
        val sameName = indices.filter { contacts[it].name.isNotEmpty() }.groupBy { contacts[it].name }

        for (list in sameName.values + byContactKey.values) pairs(list) { a, b ->
            link(a, b) { it.certain || DuplicateReason.NAME in it.reasons }
        }
        // Different names with one number are often a family. They must not hide a real duplicate among them.
        val single = indices.filterTo(HashSet()) { sets.sizeOf(it) == 1 }
        for (list in byContactKey.values) pairs(list.filter { it in single }) { a, b -> link(a, b) { true } }

        val reasons = HashMap<Int, MutableSet<DuplicateReason>>()
        for ((index, found) in links) reasons.getOrPut(sets.find(index)) { HashSet() } += found
        return indices.groupBy { sets.find(it) }.filterValues { it.size > 1 }.map { (root, members) ->
            DuplicateGroup(
                ids = members.map { contacts[it].id },
                certain = members.all { certain.find(it) == certain.find(members.first()) },
                reasons = reasons[root].orEmpty(),
            )
        }.sortedByDescending { it.certain }
    }

    /** Contacts among [others] that may be the same as [candidate], certain ones first. */
    fun matches(candidate: DuplicateKeys, others: List<DuplicateKeys>): List<DuplicateMatch> =
        others.mapNotNull { compare(candidate, it) }.sortedByDescending { it.certain }

    /** What makes [b] a possible duplicate of [a], or null. The id in the result is the one of [b]. */
    private fun compare(a: DuplicateKeys, b: DuplicateKeys): DuplicateMatch? {
        val reasons = HashSet<DuplicateReason>()
        if (a.name.isNotEmpty() && a.name == b.name) reasons += DuplicateReason.NAME
        if (a.numbers.any { it in b.numbers }) reasons += DuplicateReason.NUMBER
        if (a.emails.any { it in b.emails }) reasons += DuplicateReason.EMAIL
        val shared = DuplicateReason.NUMBER in reasons || DuplicateReason.EMAIL in reasons
        if (reasons.isEmpty() || (!shared && differ(a.birthday, b.birthday))) return null
        val namesFit = a.name.containsAll(b.name) || b.name.containsAll(a.name)
        return DuplicateMatch(b.id, certain = shared && namesFit, reasons)
    }

    /** Dates are `YYYY-MM-DD` or `--MM-DD`. Without a year only day and month can be compared. */
    private fun differ(a: String?, b: String?): Boolean {
        if (a == null || b == null) return false
        return if (a.startsWith("--") || b.startsWith("--")) a.takeLast(5) != b.takeLast(5) else a != b
    }

    /** Lower-case words without accents and titles; „ue“ and „ü“ are the same, but not the „ue“ in „Bauer“. */
    private fun words(text: String): List<String> =
        Normalizer.normalize(text.lowercase(Locale.ROOT).replace("ß", "ss"), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .map { it.replace(Regex("(?<![aeiouq])([aou])e"), "$1") }
            .filter { it.isNotEmpty() && it !in TITLES }
            .sorted()

    private inline fun pairs(list: List<Int>, action: (Int, Int) -> Unit) {
        for (i in list.indices) for (j in i + 1 until list.size) action(list[i], list[j])
    }

    /** Joins indices into disjoint sets. */
    private class Sets(size: Int) {
        private val parent = IntArray(size) { it }
        private val sizes = IntArray(size) { 1 }

        fun find(i: Int): Int {
            var root = i
            while (parent[root] != root) root = parent[root]
            var at = i
            while (parent[at] != root) at = parent[at].also { parent[at] = root }
            return root
        }

        fun sizeOf(i: Int): Int = sizes[find(i)]

        fun join(a: Int, b: Int) {
            val x = find(a)
            val y = find(b)
            if (x == y) return
            val (big, small) = if (sizes[x] >= sizes[y]) x to y else y to x
            parent[small] = big
            sizes[big] += sizes[small]
        }
    }
}
