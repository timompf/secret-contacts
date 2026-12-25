package de.timompf.secretcontacts.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class CallDirection { INCOMING, OUTGOING, MISSED, REJECTED }

data class CallEntry(
    val id: Long,
    val number: String,
    val direction: CallDirection,
    val time: Long,
    val durationSeconds: Long,
    val simId: String?,
)

/** Reads the phone's own call history. The app keeps no history of its own and deletes nothing. */
object CallLogRepository {
    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    suspend fun load(context: Context, limit: Int = 500): List<CallEntry> = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext emptyList()
        val result = ArrayList<CallEntry>()
        try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.PHONE_ACCOUNT_ID),
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                while (c.moveToNext() && result.size < limit) {
                    val direction = when (c.getInt(2)) {
                        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
                        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
                        CallLog.Calls.REJECTED_TYPE, CallLog.Calls.BLOCKED_TYPE -> CallDirection.REJECTED
                        else -> CallDirection.INCOMING
                    }
                    result += CallEntry(c.getLong(0), c.getString(1).orEmpty(), direction, c.getLong(3), c.getLong(4), c.getString(5))
                }
            }
        } catch (e: SecurityException) {
            return@withContext emptyList()
        }
        result
    }
}
