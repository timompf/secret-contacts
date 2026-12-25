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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import de.timompf.secretcontacts.ui.common.SectionCard
import de.timompf.secretcontacts.ui.contacts.SimChoiceDialog
import de.timompf.secretcontacts.ui.theme.BookColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: App, onImport: () -> Unit, onChangeBooks: () -> Unit, onConnect: () -> Unit, onLoggedOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val rows by app.repository.rows.collectAsStateWithLifecycle(initialValue = emptyList())
    val status by app.repository.status.collectAsStateWithLifecycle(initialValue = SyncStatus())
    val pending by app.repository.pendingCount.collectAsStateWithLifecycle(initialValue = 0)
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_settings)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // --- Account ---------------------------------------------------------------------
            if (account == null) {
                SectionCard(stringResource(R.string.settings_account)) {
                    Row2(stringResource(R.string.no_server_title), stringResource(R.string.no_server_sub))
                    Row2(stringResource(R.string.connect_title), stringResource(R.string.connect_sub), onClick = onConnect)
                }
            } else SectionCard(stringResource(R.string.settings_account)) {
                Row2(account.username, account.url)
                val last = books.maxOfOrNull { it.lastSync } ?: 0L
                val syncText = when {
                    status.running -> stringResource(R.string.sync_running)
                    status.failed -> status.message ?: stringResource(R.string.error_unknown)
                    last == 0L -> stringResource(R.string.sync_never)
                    else -> stringResource(R.string.sync_last, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(last)))
                }
                Row2(
                    stringResource(R.string.sync_now),
                    if (pending > 0 && !status.running) syncText + "\n" + stringResource(R.string.sync_pending, pending) else syncText,
                    error = status.failed,
                    onClick = if (status.running) null else { { scope.launch { app.repository.syncAll() }; Unit } },
                )
                val conflicts = remember(status) { app.prefs.lastConflicts }
                if (conflicts.isNotEmpty()) {
                    Row2(
                        stringResource(R.string.conflict_title),
                        stringResource(R.string.conflict_text, conflicts) + "\n" + stringResource(R.string.conflict_dismiss),
                        onClick = { app.prefs.lastConflicts = ""; tick++ },
                    )
                }
                Row2(stringResource(R.string.books_change_title), stringResource(R.string.books_change_sub), onClick = onChangeBooks)
                Row2(stringResource(R.string.logout), stringResource(R.string.logout_sub), onClick = { confirmLogout = true })
            }

            // --- Books -----------------------------------------------------------------------
            Text(stringResource(R.string.settings_books), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            for (book in books) {
                SectionCard(title = null) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (book.visibleToOtherApps) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(BookColors[book.color.mod(BookColors.size)]))
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(book.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.book_count, counts[book.id] ?: 0) +
                                    if (book.isLocal) " · " + stringResource(R.string.book_local) else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.book_visible)) },
                        supportingContent = {
                            Text(stringResource(if (book.visibleToOtherApps) R.string.book_visible_on else R.string.book_visible_off))
                        },
                        trailingContent = {
                            Switch(
                                checked = book.visibleToOtherApps,
                                onCheckedChange = { on ->
                                    if (on) confirmVisible = book else scope.launch { app.repository.setVisible(book.id, false) }
                                },
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                    if (sims.size > 1) {
                        Row2(
                            stringResource(R.string.sim_for_book),
                            sims.firstOrNull { it.id == book.defaultSim }?.label ?: stringResource(R.string.sim_ask),
                            onClick = { simFor = book },
                        )
                    }
                    Row2(stringResource(R.string.export_title), stringResource(R.string.export_sub), onClick = {
                        exportBook = book
                        exportTarget.launch(book.name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").ifBlank { "kontakte" } + ".vcf")
                    })
                    if (book.isLocal) {
                        Row {
                            TextButton(onClick = { renameBook = book }, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.book_rename)) }
                            TextButton(onClick = { deleteBook = book }) { Text(stringResource(R.string.book_delete), color = MaterialTheme.colorScheme.error) }
                        }
                    }
                    book.lastError?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    }
                }
            }

            OutlinedButton(onClick = { newBook = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.book_new))
            }

            // --- Calls -----------------------------------------------------------------------
            Text(stringResource(R.string.settings_calls), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            SectionCard(title = null) {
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
                    stringResource(if (Sims.hasPermission(context)) R.string.perm_phone_on else R.string.perm_phone_off),
                    ok = remember(tick) { Sims.hasPermission(context) },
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
                Row2(stringResource(R.string.perm_restricted), stringResource(R.string.perm_restricted_sub), onClick = {
                    open(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.directory_title)) },
                    supportingContent = { Text(stringResource(R.string.directory_sub)) },
                    trailingContent = {
                        Switch(checked = directory, onCheckedChange = { on ->
                            if (on) confirmDirectory = true else {
                                directory = false
                                app.prefs.directoryEnabled = false
                                notifyDirectoryChange(context)
                            }
                        })
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }

            // --- Import and about ------------------------------------------------------------
            SectionCard(stringResource(R.string.settings_data)) {
                Row2(stringResource(R.string.import_title), stringResource(R.string.import_sub), onClick = onImport)
            }
            SectionCard(stringResource(R.string.settings_about)) {
                Row2(stringResource(R.string.app_name), stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
            }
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

@Composable
private fun Row2(title: String, subtitle: String, error: Boolean = false, onClick: (() -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = {
            if (subtitle.isNotEmpty()) Text(subtitle, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth(),
    )
}

@Composable
private fun StatusRow(title: String, subtitle: String, ok: Boolean, onFix: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = {
            Icon(
                if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = stringResource(if (ok) R.string.state_ok else R.string.state_missing),
                tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        },
        trailingContent = { if (!ok) TextButton(onClick = onFix) { Text(stringResource(R.string.allow)) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
