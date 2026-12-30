package de.timompf.secretcontacts.core.sim

/** Picks the SIM for an outgoing call: number before contact before book, null means „ask“. */
object SimResolver {
    fun resolve(numberSim: String?, contactSim: String?, bookSim: String?, available: List<String>): String? {
        if (available.size == 1) return available.first()
        val wanted = listOf(numberSim, contactSim, bookSim).firstOrNull { !it.isNullOrEmpty() }
        return wanted?.takeIf { it in available }
    }
}
