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

    var lastConflicts: String
        get() = prefs.getString("conflicts", "").orEmpty()
        set(value) = prefs.edit().putString("conflicts", value).apply()

    /** Country used to read numbers written without country code. */
    fun region(): String {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val iso = runCatching { telephony?.simCountryIso?.takeIf { it.isNotBlank() } ?: telephony?.networkCountryIso }.getOrNull()
        return (iso?.takeIf { it.isNotBlank() } ?: Locale.getDefault().country.ifBlank { "DE" }).uppercase(Locale.ROOT)
    }
}
