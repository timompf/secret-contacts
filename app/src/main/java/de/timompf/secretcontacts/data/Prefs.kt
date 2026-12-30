package de.timompf.secretcontacts.data

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/** Small settings that are not part of the contact data. */
class Prefs(private val context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Experiment: let the phone app look up single numbers of hidden books. */
    var directoryEnabled: Boolean
        get() = prefs.getBoolean("directory", false)
        set(value) = prefs.edit().putBoolean("directory", value).apply()

    /** True once the first setup is finished, with or without a server. */
    var setupDone: Boolean
        get() = prefs.getBoolean("setupDone", false)
        set(value) = prefs.edit().putBoolean("setupDone", value).apply()

    /** LAST, FIRST, ORG or RECENT. */
    var sortMode: String
        get() = prefs.getString("sortMode", "LAST") ?: "LAST"
        set(value) = prefs.edit().putString("sortMode", value).apply()

    /** Version of the derived columns; a lower stored value triggers a re-index. */
    var indexVersion: Int
        get() = prefs.getInt("indexVersion", 0)
        set(value) = prefs.edit().putInt("indexVersion", value).apply()

    var lastConflicts: String
        get() = prefs.getString("conflicts", "").orEmpty()
        set(value) = prefs.edit().putString("conflicts", value).apply()

    /** Pairs of contacts that are not the same person, see `DuplicateFinder.pairKey`. */
    var dismissedDuplicates: Set<String>
        get() = prefs.getStringSet("dismissedDuplicates", emptySet()).orEmpty().toSet()
        set(value) = prefs.edit().putStringSet("dismissedDuplicates", value).apply()

    /** Country used to read numbers written without country code. */
    fun region(): String {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val iso = runCatching { telephony?.simCountryIso?.takeIf { it.isNotBlank() } ?: telephony?.networkCountryIso }.getOrNull()
        return (iso?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country.ifBlank { "DE" }).uppercase(Locale.ROOT)
    }
}
