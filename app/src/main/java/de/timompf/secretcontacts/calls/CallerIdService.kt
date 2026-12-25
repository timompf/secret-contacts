package de.timompf.secretcontacts.calls

import android.telecom.Call
import android.telecom.CallScreeningService
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.core.model.Visibility
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android asks this service about incoming calls from numbers that are not in the Android contact store.
 * It never blocks or changes a call. It only looks the number up in the app's books and shows the name.
 */
class CallerIdService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        // Answer first: the call must never wait for the lookup.
        respondToCall(callDetails, CallResponse.Builder().build())
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return
        val number = callDetails.handle?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return
        val app = applicationContext as App
        app.scope.launch(Dispatchers.IO) {
            val owner = runCatching { app.repository.ownerOf(number) }.getOrNull() ?: return@launch
            val book = app.repository.book(owner.bookId) ?: return@launch
            // Visible contacts are already known to the phone app.
            if (Visibility.effective(owner.visibility, book.visibleToOtherApps) && app.mirror.hasPermission()) return@launch
            launch(Dispatchers.Main) { CallerOverlay.show(app, owner.displayName, book.name) }
        }
    }
}
