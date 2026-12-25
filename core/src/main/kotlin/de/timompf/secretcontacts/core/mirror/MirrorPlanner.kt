package de.timompf.secretcontacts.core.mirror

/** One contact as a candidate for the Android contact store. */
data class MirrorSource(val sourceId: String, val visible: Boolean, val hash: String)

data class MirrorPlan(val insert: List<String>, val update: List<String>, val delete: List<String>) {
    val isEmpty: Boolean get() = insert.isEmpty() && update.isEmpty() && delete.isEmpty()
}

/**
 * Compares what should be in the Android contact store with what is there.
 * Contacts of hidden books never appear in [MirrorPlan.insert] or [MirrorPlan.update].
 */
object MirrorPlanner {
    fun plan(sources: List<MirrorSource>, mirrored: Map<String, String>): MirrorPlan {
        val wanted = LinkedHashMap<String, String>()
        for (s in sources) if (s.visible) wanted[s.sourceId] = s.hash
        val insert = wanted.keys.filter { it !in mirrored }
        val update = wanted.filter { (id, hash) -> mirrored.containsKey(id) && mirrored[id] != hash }.keys.toList()
        val delete = mirrored.keys.filter { it !in wanted }
        return MirrorPlan(insert, update, delete)
    }
}
