package de.timompf.secretcontacts.core.sim

/** Picks the SIM for an outgoing call: contact before book, null means „ask“. */
object SimResolver {
    fun resolve(contactSim: String?, bookSim: String?, available: List<String>): String? {
        if (available.size == 1) return available.first()
        val wanted = contactSim?.takeIf { it.isNotEmpty() } ?: bookSim?.takeIf { it.isNotEmpty() }
        return wanted?.takeIf { it in available }
    }
}
