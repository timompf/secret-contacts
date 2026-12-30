package de.timompf.secretcontacts.ui.settings

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhoneCallback
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.BuildConfig
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.calls.CallerOverlay
import de.timompf.secretcontacts.calls.Sims
import de.timompf.secretcontacts.data.SyncStatus
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.ui.common.LineRow
import de.timompf.secretcontacts.ui.common.PrimaryButton
import de.timompf.secretcontacts.ui.common.ScreenTitle
import de.timompf.secretcontacts.ui.common.VisibilityIcon
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.common.coralSwitchColors
import de.timompf.secretcontacts.ui.common.largeFont
import de.timompf.secretcontacts.ui.common.tabOrder
import de.timompf.secretcontacts.ui.contacts.SimChoiceDialog
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun SettingsScreen(app: App, onImport: () -> Unit, onDuplicates: () -> Unit, onChangeBooks: () -> Unit, onConnect: () -> Unit, onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val rows by app.repository.rows.collectAsStateWithLifecycle(initialValue = emptyList())
    val status by app.repository.status.collectAsStateWithLifecycle(initialValue = SyncStatus())
    val pending by app.repository.pendingCount.collectAsStateWithLifecycle(initialValue = 0)
    val duplicates by app.repository.duplicates.collectAsStateWithLifecycle(initialValue = null)
    var tick by remember { mutableIntStateOf(0) }
    val account = remember(tick) { app.repository.account() }
    var confirmVisible by remember { mutableStateOf<BookEntity?>(null) }
    var simFor by remember { mutableStateOf<BookEntity?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmDirectory by remember { mutableStateOf(false) }
    var directory by remember { mutableStateOf(app.prefs.directoryEnabled) }
    var newBook by remember { mutableStateOf(false) }
    var renameBook by remember { mutableStateOf<BookEntity?>(null) }
    var deleteBook by remember { mutableStateOf<BookEntity?>(null) }
    var exportBook by remember { mutableStateOf<BookEntity?>(null) }
    val exportTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/x-vcard")) { uri ->
        val book = exportBook
        exportBook = null
        if (uri != null && book != null) {
            scope.launch {
                val ok = runCatching {
                    val text = app.repository.exportBook(book.id)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                            ?: error("no stream")
                    }
                }.isSuccess
                Toast.makeText(context, if (ok) R.string.export_done else R.string.export_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Permission states can change while the user is in the system settings.
    LifecycleResumeEffect(Unit) {
        tick++
        onPauseOrDispose { }
    }
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }
    val hasRole = remember(tick) { roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true }
    val canOverlay = remember(tick) { CallerOverlay.canShow(context) }
    val batteryFree = remember(tick) {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true
    }
    val hasPhone = remember(tick) { Sims.hasPermission(context) }
    val sims = remember(tick) { Sims.available(context) }
    val counts = remember(rows) { rows.groupingBy { it.bookId }.eachCount() }

    var bookWaitingForPermission by remember { mutableStateOf<BookEntity?>(null) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val book = bookWaitingForPermission
        bookWaitingForPermission = null
        if (book != null && result.values.all { it }) scope.launch { app.repository.setVisible(book.id, true) }
    }
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tick++ }
    val phonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }

    val allGranted = hasRole && canOverlay && hasPhone && batteryFree
    var showAccount by rememberSaveable { mutableStateOf(false) }
    // Open from the start while something is missing, otherwise out of the way.
    var showCalls by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val callsOpen = showCalls ?: !allGranted

    val scheme = MaterialTheme.colorScheme
    SystemBarIcons(top = scheme.background, bottom = scheme.surface)
    Column(Modifier.fillMaxSize().background(scheme.background).statusBarsPadding().verticalScroll(rememberScrollState())) {
        ScreenTitle(stringResource(R.string.nav_settings))

        // --- Books ---------------------------------------------------------------------------
        Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (book in tabOrder(books)) {
                BookCard(
                    book = book,
                    count = counts[book.id] ?: 0,
                    simLabel = if (sims.size > 1) sims.firstOrNull { it.id == book.defaultSim }?.label ?: stringResource(R.string.sim_ask) else null,
                    onVisible = { on -> if (on) confirmVisible = book else scope.launch { app.repository.setVisible(book.id, false) } },
                    onSim = { simFor = book },
                    onExport = {
                        exportBook = book
                        exportTarget.launch(book.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").ifBlank { "kontakte" } + ".vcf")
                    },
                    onRename = { renameBook = book },
                    onDelete = { deleteBook = book },
                )
            }
        }
        TextButton(onClick = { newBook = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.book_new))
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            // --- Account ---------------------------------------------------------------------
            if (account == null) {
                LineRow(Icons.Outlined.PhoneAndroid, stringResource(R.string.no_server_title), stringResource(R.string.no_server_sub))
                LinkRow(Icons.Outlined.Dns, stringResource(R.string.connect_title), stringResource(R.string.connect_sub), onClick = onConnect)
            } else {
                val last = books.maxOfOrNull { it.lastSync } ?: 0L
                val syncText = when {
                    status.running -> stringResource(R.string.sync_running)
                    status.failed -> status.message ?: stringResource(R.string.error_unknown)
                    last == 0L -> stringResource(R.string.sync_never)
                    else -> stringResource(R.string.sync_last, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last)))
                }
                LineRow(
                    if (status.failed) Icons.Outlined.SyncProblem else Icons.Outlined.Sync,
                    stringResource(R.string.sync_title),
                    if (pending > 0 && !status.running) syncText + "\n" + stringResource(R.string.sync_pending, pending) else syncText,
                    iconTint = if (status.failed) scheme.error else scheme.onSurfaceVariant,
                    subtitleColor = if (status.failed) scheme.error else scheme.onSurfaceVariant,
                ) {
                    PrimaryButton(
                        onClick = { scope.launch { app.repository.syncAll() } },
                        enabled = !status.running,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                    ) { Text(stringResource(R.string.sync_button)) }
                }
                val conflicts = remember(status, tick) { app.prefs.lastConflicts }
                if (conflicts.isNotEmpty()) {
                    LineRow(
                        Icons.Outlined.Info,
                        stringResource(R.string.conflict_title),
                        stringResource(R.string.conflict_text, conflicts) + "\n" + stringResource(R.string.conflict_dismiss),
                        Modifier.clickable { app.prefs.lastConflicts = ""; tick++ },
                    )
                }
                GroupRow(Icons.Outlined.Dns, stringResource(R.string.settings_account_group), account.username, showAccount) { showAccount = !showAccount }
                if (showAccount) {
                    LineRow(null, account.username, account.url, Modifier.padding(start = 38.dp), divider = false)
                    LinkRow(null, stringResource(R.string.books_change_title), stringResource(R.string.books_change_sub), Modifier.padding(start = 38.dp), divider = false, onClick = onChangeBooks)
                    LinkRow(null, stringResource(R.string.logout), stringResource(R.string.logout_sub), Modifier.padding(start = 38.dp), divider = false) { confirmLogout = true }
                }
            }

            // --- Calls -----------------------------------------------------------------------
            GroupRow(
                Icons.Outlined.PhoneCallback,
                stringResource(R.string.settings_calls_group),
                stringResource(if (allGranted) R.string.calls_all_granted else R.string.calls_missing),
                callsOpen,
                error = !allGranted,
            ) { showCalls = !callsOpen }
            if (callsOpen) {
                StatusRow(
                    stringResource(R.string.perm_role),
                    stringResource(if (hasRole) R.string.perm_role_on else R.string.perm_role_off),
                    ok = hasRole,
                ) {
                    val intent = roleManager?.takeIf { it.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) }
                        ?.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    if (intent != null) roleRequest.launch(intent)
                }
                StatusRow(
                    stringResource(R.string.perm_overlay),
                    stringResource(if (canOverlay) R.string.perm_overlay_on else R.string.perm_overlay_off),
                    ok = canOverlay,
                ) {
                    open(context, Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                }
                StatusRow(
                    stringResource(R.string.perm_phone),
                    stringResource(if (hasPhone) R.string.perm_phone_on else R.string.perm_phone_off),
                    ok = hasPhone,
                ) {
                    phonePermission.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS, Manifest.permission.CALL_PHONE, Manifest.permission.READ_CALL_LOG))
                }
                StatusRow(
                    stringResource(R.string.perm_battery),
                    stringResource(if (batteryFree) R.string.perm_battery_on else R.string.perm_battery_off),
                    ok = batteryFree,
                ) {
                    open(context, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")))
                }
                LinkRow(null, stringResource(R.string.perm_restricted), stringResource(R.string.perm_restricted_sub), Modifier.padding(start = 38.dp), divider = false) {
                    open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                }
            }
            LineRow(
                Icons.Outlined.Science,
                stringResource(R.string.directory_title),
                stringResource(R.string.directory_sub),
                // The whole line is the switch, so that it is read out together with its name.
                Modifier.toggleable(directory, role = Role.Switch) { on ->
                    if (on) confirmDirectory = true else {
                        directory = false
                        app.prefs.directoryEnabled = false
                        notifyDirectoryChange(context)
                    }
                },
            ) {
                Switch(checked = directory, onCheckedChange = null, colors = coralSwitchColors())
            }

            // --- Duplicates, import and about ------------------------------------------------------------
            val found = duplicates?.size
            LinkRow(
                Icons.Outlined.ContentCopy,
                stringResource(R.string.duplicates_title),
                when (found) {
                    null -> stringResource(R.string.duplicates_sub)
                    0 -> stringResource(R.string.duplicates_none)
                    else -> pluralStringResource(R.plurals.duplicates_count, found, found)
                },
                onClick = onDuplicates,
            )
            LinkRow(Icons.Outlined.FileDownload, stringResource(R.string.import_title), stringResource(R.string.import_sub), onClick = onImport)
            LineRow(Icons.Outlined.Info, stringResource(R.string.app_name), stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
            Spacer(Modifier.height(24.dp))
        }
    }

    confirmVisible?.let { book ->
        AlertDialog(
            onDismissRequest = { confirmVisible = null },
            title = { Text(stringResource(R.string.visible_confirm_title, book.name)) },
            text = { Text(stringResource(R.string.visible_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmVisible = null
                    if (app.mirror.hasPermission()) {
                        scope.launch { app.repository.setVisible(book.id, true) }
                    } else {
                        bookWaitingForPermission = book
                        contactsPermission.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
                    }
                }) { Text(stringResource(R.string.visible_confirm_yes)) }
            },
            dismissButton = { TextButton(onClick = { confirmVisible = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    simFor?.let { book ->
        SimChoiceDialog(
            title = stringResource(R.string.sim_for_book),
            noneLabel = stringResource(R.string.sim_ask),
            selected = book.defaultSim,
            onDismiss = { simFor = null },
            onPick = { sim ->
                simFor = null
                scope.launch { app.repository.setBookSim(book.id, sim) }
            },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.logout_confirm_title)) },
            text = { Text(stringResource(R.string.logout_confirm_text, pending)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLogout = false
                    scope.launch {
                        if (!app.repository.logout()) onLoggedOut() else tick++
                    }
                }) { Text(stringResource(R.string.logout), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (newBook) {
        NameDialog(stringResource(R.string.book_new), "", onDismiss = { newBook = false }) { name ->
            newBook = false
            scope.launch { app.repository.createLocalBook(name) }
        }
    }
    renameBook?.let { book ->
        NameDialog(stringResource(R.string.book_rename), book.name, onDismiss = { renameBook = null }) { name ->
            renameBook = null
            scope.launch { app.repository.renameBook(book.id, name) }
        }
    }
    deleteBook?.let { book ->
        AlertDialog(
            onDismissRequest = { deleteBook = null },
            title = { Text(stringResource(R.string.book_delete_title, book.name)) },
            text = { Text(stringResource(R.string.book_delete_text, counts[book.id] ?: 0)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteBook = null
                    scope.launch { app.repository.deleteLocalBook(book.id) }
                }) { Text(stringResource(R.string.book_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteBook = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDirectory) {
        AlertDialog(
            onDismissRequest = { confirmDirectory = false },
            title = { Text(stringResource(R.string.directory_title)) },
            text = { Text(stringResource(R.string.directory_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDirectory = false
                    directory = true
                    app.prefs.directoryEnabled = true
                    notifyDirectoryChange(context)
                }) { Text(stringResource(R.string.directory_enable)) }
            },
            dismissButton = { TextButton(onClick = { confirmDirectory = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun notifyDirectoryChange(context: Context) {
    val app = context.applicationContext as App
    app.scope.launch(Dispatchers.IO) {
        runCatching { ContactsContract.Directory.notifyDirectoryChange(context.contentResolver) }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text(stringResource(R.string.book_name)) })
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** A book in the colors of its world, with everything that can be set for it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookCard(
    book: BookEntity,
    count: Int,
    simLabel: String?,
    onVisible: (Boolean) -> Unit,
    onSim: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    WorldCard(hidden = !book.visibleToOtherApps, shape = RoundedCornerShape(26.dp)) {
        val scheme = MaterialTheme.colorScheme
        Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 6.dp)) {
            Row(
                Modifier.toggleable(book.visibleToOtherApps, role = Role.Switch, onValueChange = onVisible),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VisibilityIcon(!book.visibleToOtherApps, Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(book.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        pluralStringResource(R.plurals.book_count, count, count) + if (book.isLocal) " · " + stringResource(R.string.book_local) else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(if (book.visibleToOtherApps) R.string.book_visible_on else R.string.book_visible_off),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = book.visibleToOtherApps, onCheckedChange = null, colors = coralSwitchColors())
            }
            book.lastError?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.error, modifier = Modifier.padding(top = 8.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (simLabel != null) {
                    CardAction(Icons.Outlined.SimCard, stringResource(R.string.sim_of_book, simLabel), description = stringResource(R.string.sim_for_book) + ": " + simLabel, onClick = onSim)
                }
                CardAction(Icons.Outlined.Save, stringResource(R.string.export_title), onClick = onExport)
                if (book.isLocal) {
                    CardAction(Icons.Outlined.Edit, stringResource(R.string.book_rename), onClick = onRename)
                    CardAction(Icons.Outlined.Delete, stringResource(R.string.book_delete), color = scheme.error, onClick = onDelete)
                }
            }
        }
    }
}

@Composable
private fun CardAction(icon: ImageVector, label: String, description: String = label, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 0.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color),
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun LinkRow(icon: ImageVector?, title: String, subtitle: String, modifier: Modifier = Modifier, divider: Boolean = true, onClick: () -> Unit) {
    LineRow(icon, title, subtitle, Modifier.clickable(onClick = onClick).then(modifier), divider = divider) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Opens and closes the rows below it. */
@Composable
private fun GroupRow(icon: ImageVector, title: String, subtitle: String, open: Boolean, error: Boolean = false, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = stringResource(if (open) R.string.state_expanded else R.string.state_collapsed)
    LineRow(
        icon,
        title,
        subtitle,
        Modifier.clickable(onClick = onToggle).semantics { stateDescription = state },
        subtitleColor = if (error) scheme.error else scheme.onSurfaceVariant,
    ) {
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = scheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusRow(title: String, subtitle: String, ok: Boolean, onFix: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val state = stringResource(if (ok) R.string.state_ok else R.string.state_missing)
    val description = stringResource(R.string.allow_what, title)
    val fix = @Composable {
        TextButton(onClick = onFix, modifier = Modifier.semantics { contentDescription = description }) { Text(stringResource(R.string.allow)) }
    }
    LineRow(
        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
        title,
        subtitle,
        Modifier.semantics { stateDescription = state },
        iconTint = if (ok) scheme.onSurfaceVariant else scheme.error,
        divider = false,
        below = fix.takeIf { !ok && largeFont() },
        trailing = fix.takeIf { !ok && !largeFont() },
    )
}
