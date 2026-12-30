package de.timompf.secretcontacts.calls

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

data class SimInfo(val id: String, val label: String, internal val handle: PhoneAccountHandle)

object Sims {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    /** Whether the phone has room for two SIM cards. Needs no permission. */
    fun hasSeveralSlots(context: Context): Boolean {
        val telephony = context.getSystemService(TelephonyManager::class.java) ?: return false
        @Suppress("DEPRECATION")
        return (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) telephony.activeModemCount else telephony.phoneCount) > 1
    }

    /** The SIM cards that can place calls right now. Empty without the phone permission. */
    fun available(context: Context): List<SimInfo> {
        if (!hasPermission(context)) return emptyList()
        val telecom = context.getSystemService(TelecomManager::class.java) ?: return emptyList()
        return try {
            val sims = telecom.callCapablePhoneAccounts.mapIndexed { index, handle ->
                // The label needs a further permission on some versions; the SIM itself is usable without it.
                val label = runCatching { telecom.getPhoneAccount(handle)?.label?.toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "SIM ${index + 1}"
                SimInfo(handle.id, label, handle)
            }
            // Two cards of the same provider often have the same name.
            sims.mapIndexed { index, sim ->
                if (sims.count { it.label == sim.label } > 1) sim.copy(label = "${sim.label} (${index + 1})") else sim
            }
        } catch (e: SecurityException) {
            emptyList()
        }
    }
}

object Dialer {
    fun canCallDirectly(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED

    /** Starts the call on [sim], or on the system default when null. Falls back to the dial pad without permission. */
    fun call(context: Context, number: String, sim: SimInfo?) {
        val uri = Uri.fromParts("tel", number, null)
        val telecom = context.getSystemService(TelecomManager::class.java)
        if (telecom != null && canCallDirectly(context)) {
            try {
                val extras = Bundle()
                if (sim != null) extras.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, sim.handle)
                telecom.placeCall(uri, extras)
                return
            } catch (e: SecurityException) {
                // fall through to the dial pad
            }
        }
        openDialPad(context, number)
    }

    fun openDialPad(context: Context, number: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun sms(context: Context, number: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun email(context: Context, address: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
