package de.timompf.secretcontacts.ui.calls

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.calls.CallDirection
import de.timompf.secretcontacts.calls.CallEntry
import de.timompf.secretcontacts.calls.CallLogRepository
import de.timompf.secretcontacts.calls.Sims
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.data.db.NumberOwner
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.EmptyState
import de.timompf.secretcontacts.ui.common.rememberCaller
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallLogScreen(app: App, onOpenContact: (Long) -> Unit, onCreateContact: (String) -> Unit) {
    val context = LocalContext.current
    val owners by app.repository.owners.collectAsStateWithLifecycle(initialValue = emptyList())
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    var granted by remember { mutableStateOf(CallLogRepository.hasPermission(context)) }
    var entries by remember { mutableStateOf<List<CallEntry>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    val caller = rememberCaller()
    val sims = remember(granted, refresh) { Sims.available(context) }
    val region = remember { app.prefs.region() }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = CallLogRepository.hasPermission(context)
        refresh++
    }

    LifecycleResumeEffect(Unit) {
        granted = CallLogRepository.hasPermission(context)
        refresh++
        onPauseOrDispose { }
    }
    LaunchedEffect(granted, refresh) {
        if (granted) entries = CallLogRepository.load(context)
    }

    val ownerByKey = remember(owners) { owners.associateBy { it.matchKey } }
    val bookById = remember(books) { books.associateBy { it.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_calls)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                !granted -> EmptyState(
                    icon = Icons.Filled.History,
                    text = stringResource(R.string.calls_permission_text),
                    buttonLabel = stringResource(R.string.calls_permission_button),
                    onClick = { permission.launch(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS)) },
                    modifier = Modifier.padding(top = 48.dp),
                )
                entries.isEmpty() -> EmptyState(Icons.Filled.History, stringResource(R.string.calls_empty), Modifier.padding(top = 48.dp))
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    var lastDay = ""
                    for (entry in entries) {
                        val day = dayLabel(context, entry.time)
                        if (day != lastDay) {
                            lastDay = day
                            item(key = "d-$day") {
                                Text(
                                    day,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 28.dp, top = 16.dp, bottom = 4.dp),
                                )
                            }
                        }
                        item(key = entry.id) {
                            val owner = ownerByKey[PhoneNumbers.matchKey(entry.number, region)]
                            val book = owner?.let { bookById[it.bookId] }
                            CallRow(
                                entry = entry,
                                owner = owner,
                                hidden = book != null && owner != null && !Visibility.effective(owner.visibility, book.visibleToOtherApps),
                                prettyNumber = PhoneNumbers.pretty(entry.number, region),
                                simLabel = if (sims.size > 1) sims.firstOrNull { it.id == entry.simId }?.label else null,
                                onCall = { force -> caller.call(entry.number, owner?.sim, book?.defaultSim, forcePicker = force) },
                                onOpenContact = owner?.let { { onOpenContact(it.contactId) } },
                                onCreateContact = { onCreateContact(entry.number) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun dayLabel(context: android.content.Context, time: Long): String {
    val today = Calendar.getInstance()
    val day = Calendar.getInstance().apply { timeInMillis = time }
    fun same(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    if (same(today, day)) return context.getString(R.string.today)
    today.add(Calendar.DAY_OF_YEAR, -1)
    if (same(today, day)) return context.getString(R.string.yesterday)
    return DateFormat.getDateInstance(DateFormat.FULL).format(Date(time))
}

private fun duration(seconds: Long): String = if (seconds >= 60) "${seconds / 60} min ${seconds % 60} s" else "$seconds s"

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CallRow(
    entry: CallEntry,
    owner: NumberOwner?,
    hidden: Boolean,
    prettyNumber: String,
    simLabel: String?,
    onCall: (Boolean) -> Unit,
    onOpenContact: (() -> Unit)?,
    onCreateContact: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val missed = entry.direction == CallDirection.MISSED
    val title = owner?.displayName ?: prettyNumber.ifBlank { stringResource(R.string.calls_unknown_number) }
    Box {
        ListItem(
            modifier = Modifier.combinedClickable(
                onClick = { if (entry.number.isNotBlank()) onCall(false) },
                onLongClick = { menu = true },
            ),
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            leadingContent = { Avatar(owner?.displayName ?: "#") },
            headlineContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hidden) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.hidden), tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                    }
                }
            },
            supportingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (icon, label) = when (entry.direction) {
                        CallDirection.INCOMING -> Icons.AutoMirrored.Filled.CallReceived to R.string.call_incoming
                        CallDirection.OUTGOING -> Icons.AutoMirrored.Filled.CallMade to R.string.call_outgoing
                        CallDirection.MISSED -> Icons.AutoMirrored.Filled.CallMissed to R.string.call_missed
                        CallDirection.REJECTED -> Icons.Filled.Block to R.string.call_rejected
                    }
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (missed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.time))
                    val parts = listOfNotNull(
                        stringResource(label),
                        time,
                        duration(entry.durationSeconds).takeIf { entry.durationSeconds > 0 },
                        simLabel,
                    )
                    Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            trailingContent = {
                if (entry.number.isNotBlank()) {
                    IconButton(onClick = { onCall(false) }) {
                        Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.call_back), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
        )
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (onOpenContact != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.contact_open)) },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    onClick = { menu = false; onOpenContact() },
                )
            } else if (entry.number.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.contact_create_from_number)) },
                    leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                    onClick = { menu = false; onCreateContact() },
                )
            }
            if (entry.number.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.call_choose_sim)) },
                    leadingIcon = { Icon(Icons.Filled.Call, contentDescription = null) },
                    onClick = { menu = false; onCall(true) },
                )
            }
        }
    }
}
