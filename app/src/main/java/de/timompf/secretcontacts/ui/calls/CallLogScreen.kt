package de.timompf.secretcontacts.ui.calls

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallMissed
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import de.timompf.secretcontacts.ui.common.EmptyState
import de.timompf.secretcontacts.ui.common.ScreenTitle
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.common.rememberCaller
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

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

    val background = MaterialTheme.colorScheme.background
    SystemBarIcons(top = background, bottom = MaterialTheme.colorScheme.surface)
    Column(Modifier.fillMaxSize().background(background).statusBarsPadding()) {
        ScreenTitle(stringResource(R.string.nav_calls))
        when {
            !granted -> EmptyState(
                icon = Icons.Outlined.History,
                text = stringResource(R.string.calls_permission_text),
                buttonLabel = stringResource(R.string.calls_permission_button),
                onClick = { permission.launch(arrayOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS)) },
                modifier = Modifier.padding(top = 48.dp),
            )
            entries.isEmpty() -> EmptyState(Icons.Outlined.History, stringResource(R.string.calls_empty), Modifier.padding(top = 48.dp))
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                var lastDay = ""
                for (entry in entries) {
                    val day = dayLabel(context, entry.time)
                    if (day != lastDay) {
                        lastDay = day
                        item(key = "d-$day") {
                            Text(day, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp).semantics { heading() })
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
                            onCall = { force -> caller.call(entry.number, owner?.numberSim, owner?.sim, book?.defaultSim, forcePicker = force) },
                            onOpenContact = owner?.let { { onOpenContact(it.contactId) } },
                            onCreateContact = { onCreateContact(entry.number) },
                        )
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
    WorldCard(hidden) {
        val scheme = MaterialTheme.colorScheme
        val (icon, label) = when (entry.direction) {
            CallDirection.INCOMING -> Icons.AutoMirrored.Outlined.CallReceived to R.string.call_incoming
            CallDirection.OUTGOING -> Icons.AutoMirrored.Outlined.CallMade to R.string.call_outgoing
            CallDirection.MISSED -> Icons.AutoMirrored.Outlined.CallMissed to R.string.call_missed
            CallDirection.REJECTED -> Icons.Outlined.Block to R.string.call_rejected
        }
        Row(
            Modifier
                .combinedClickable(
                    enabled = entry.number.isNotBlank(),
                    onClickLabel = stringResource(R.string.call),
                    onLongClickLabel = stringResource(R.string.more),
                    onClick = { onCall(false) },
                    onLongClick = { menu = true },
                )
                .heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = if (missed) scheme.error else scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (hidden) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Outlined.Lock, contentDescription = stringResource(R.string.hidden), modifier = Modifier.size(14.dp))
                    }
                }
                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(entry.time))
                val parts = listOfNotNull(
                    stringResource(label),
                    time,
                    duration(entry.durationSeconds).takeIf { entry.durationSeconds > 0 },
                    simLabel,
                )
                Text(
                    parts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (missed) scheme.error else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (owner == null && entry.number.isNotBlank()) {
                IconButton(onClick = onCreateContact) {
                    Icon(Icons.Outlined.PersonAdd, contentDescription = stringResource(R.string.contact_create_for, title))
                }
            }
            if (entry.number.isNotBlank()) {
                IconButton(onClick = { onCall(false) }) {
                    Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.call_name, title))
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (onOpenContact != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.contact_open)) },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    onClick = { menu = false; onOpenContact() },
                )
            } else if (entry.number.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.contact_create_from_number)) },
                    leadingIcon = { Icon(Icons.Outlined.PersonAdd, contentDescription = null) },
                    onClick = { menu = false; onCreateContact() },
                )
            }
            if (entry.number.isNotBlank()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.call_choose_sim)) },
                    leadingIcon = { Icon(Icons.Outlined.Call, contentDescription = null) },
                    onClick = { menu = false; onCall(true) },
                )
            }
        }
    }
}
