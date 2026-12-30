package de.timompf.secretcontacts.ui.common

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.calls.Dialer
import de.timompf.secretcontacts.calls.SimInfo
import de.timompf.secretcontacts.calls.Sims
import de.timompf.secretcontacts.core.sim.SimResolver

class CallRequest(val number: String, val numberSim: String?, val contactSim: String?, val bookSim: String?, val forcePicker: Boolean)

/** Places calls: asks for the phone permissions once, then picks the SIM (number, then contact, then book, otherwise asks). */
class Caller internal constructor(private val start: (CallRequest) -> Unit) {
    fun call(number: String, numberSim: String? = null, contactSim: String? = null, bookSim: String? = null, forcePicker: Boolean = false) {
        if (number.isNotBlank()) start(CallRequest(number, numberSim, contactSim, bookSim, forcePicker))
    }
}

@Composable
fun rememberCaller(): Caller {
    val context = LocalContext.current
    var waitingForPermission by remember { mutableStateOf<CallRequest?>(null) }
    var picker by remember { mutableStateOf<Pair<CallRequest, List<SimInfo>>?>(null) }

    val proceed: (CallRequest) -> Unit = remember {
        { request ->
            val sims = Sims.available(context)
            val chosen = if (request.forcePicker && sims.size > 1) null
            else SimResolver.resolve(request.numberSim, request.contactSim, request.bookSim, sims.map { it.id })
            if (sims.size > 1 && chosen == null) {
                picker = request to sims
            } else {
                Dialer.call(context, request.number, sims.firstOrNull { it.id == chosen })
            }
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Also without permission the call still works, through the dial pad.
        waitingForPermission?.let(proceed)
        waitingForPermission = null
    }

    picker?.let { (request, sims) ->
        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(stringResource(R.string.sim_pick_title)) },
            text = {
                Column {
                    for (sim in sims) {
                        ListItem(
                            headlineContent = { Text(sim.label) },
                            leadingContent = { Icon(Icons.Filled.SimCard, contentDescription = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable {
                                picker = null
                                Dialer.call(context, request.number, sim)
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { picker = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    return remember {
        Caller { request ->
            if (Dialer.canCallDirectly(context) && Sims.hasPermission(context)) {
                proceed(request)
            } else {
                waitingForPermission = request
                permissions.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS))
            }
        }
    }
}
