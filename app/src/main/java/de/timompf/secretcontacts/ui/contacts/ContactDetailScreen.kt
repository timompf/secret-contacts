package de.timompf.secretcontacts.ui.contacts

import android.Manifest
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.calls.Dialer
import de.timompf.secretcontacts.calls.Sims
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.BookBadge
import de.timompf.secretcontacts.ui.common.SectionCard
import de.timompf.secretcontacts.ui.common.rememberCaller
import kotlinx.coroutines.launch

@Composable
fun typeLabel(type: String): String = stringResource(
    when (type) {
        ValueType.CELL -> R.string.type_mobile
        ValueType.HOME -> R.string.type_home
        ValueType.WORK -> R.string.type_work
        else -> R.string.type_other
    },
)

fun formatBirthday(value: String): String {
    Regex("^--(\\d{2})-(\\d{2})$").matchEntire(value)?.let { return "${it.groupValues[2]}.${it.groupValues[1]}." }
    Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(value)?.let { return "${it.groupValues[3]}.${it.groupValues[2]}.${it.groupValues[1]}" }
    return value
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContactDetailScreen(app: App, id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entity by app.repository.observeContact(id).collectAsStateWithLifecycle(initialValue = null)
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val current = entity
    val data = remember(current?.vcard) { current?.let(app.repository::parse) }
    val book = books.firstOrNull { it.id == current?.bookId }
    val caller = rememberCaller()
    val sims = remember { Sims.available(context) }
    val region = remember { app.prefs.region() }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTarget by remember { mutableStateOf(false) }
    var chooseSim by remember { mutableStateOf(false) }
    var chooseVisibility by remember { mutableStateOf(false) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) scope.launch { app.repository.setContactVisibility(id, Visibility.VISIBLE) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                actions = {
                    if (data != null) {
                        IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit)) }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (books.size > 1) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.move)) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) },
                                    onClick = { menu = false; chooseTarget = true },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (current == null || data == null) {
            Box(Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val bitmap = remember(data.photo) {
                    data.photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() }
                }
                if (bitmap != null) {
                    Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(CircleShape))
                } else {
                    Avatar(data.displayName, size = 96.dp)
                }
                Spacer(Modifier.height(12.dp))
                Text(data.displayName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (data.organization.isNotBlank() && data.organization != data.displayName) {
                    Text(data.organization, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (book != null) {
                    Spacer(Modifier.height(8.dp))
                    BookBadge(book, hidden = !Visibility.effective(data.visibility, book.visibleToOtherApps))
                }
            }

            // Main actions
            val firstNumber = data.phones.firstOrNull()?.value
            if (firstNumber != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FilledTonalButton(onClick = { caller.call(firstNumber, current.sim, book?.defaultSim) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.call))
                    }
                    FilledTonalButton(onClick = { Dialer.sms(context, firstNumber) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sms))
                    }
                }
            }

            if (data.phones.isNotEmpty()) {
                SectionCard(stringResource(R.string.section_phone)) {
                    for (phone in data.phones) {
                        ListItem(
                            headlineContent = { Text(PhoneNumbers.pretty(phone.value, region)) },
                            supportingContent = { Text(typeLabel(phone.type)) },
                            leadingContent = { Icon(Icons.Filled.Call, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                            trailingContent = {
                                IconButton(onClick = { Dialer.sms(context, phone.value) }) {
                                    Icon(Icons.Filled.Sms, contentDescription = stringResource(R.string.sms), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.combinedClickable(
                                onClick = { caller.call(phone.value, current.sim, book?.defaultSim) },
                                onLongClick = { caller.call(phone.value, current.sim, book?.defaultSim, forcePicker = true) },
                            ),
                        )
                    }
                    if (sims.size > 1) {
                        val simLabel = sims.firstOrNull { it.id == current.sim }?.label
                            ?: sims.firstOrNull { it.id == book?.defaultSim }?.label?.let { stringResource(R.string.sim_from_book, it) }
                            ?: stringResource(R.string.sim_ask)
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.sim_for_contact)) },
                            supportingContent = { Text(simLabel) },
                            leadingContent = { Icon(Icons.Filled.SimCard, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { chooseSim = true },
                        )
                    }
                }
            }

            if (data.emails.isNotEmpty()) {
                SectionCard(stringResource(R.string.section_email)) {
                    for (mail in data.emails) {
                        InfoRow(Icons.Filled.Email, mail.value, typeLabel(mail.type)) { Dialer.email(context, mail.value) }
                    }
                }
            }

            if (data.addresses.isNotEmpty()) {
                SectionCard(stringResource(R.string.section_address)) {
                    for (address in data.addresses) InfoRow(Icons.Filled.Place, address.formatted(), typeLabel(address.type), null)
                }
            }

            if (data.birthday != null || data.note.isNotBlank() || (data.organization.isNotBlank() && data.organization == data.displayName)) {
                SectionCard(stringResource(R.string.section_more)) {
                    data.birthday?.let { InfoRow(Icons.Filled.Cake, formatBirthday(it), stringResource(R.string.field_birthday), null) }
                    if (data.organization.isNotBlank() && data.organization == data.displayName) {
                        InfoRow(Icons.Filled.Business, data.organization, stringResource(R.string.field_organization), null)
                    }
                    if (data.note.isNotBlank()) InfoRow(Icons.AutoMirrored.Filled.Notes, data.note, stringResource(R.string.field_note), null)
                }
            }

            if (book != null) {
                SectionCard(stringResource(R.string.section_visibility)) {
                    val bookState = stringResource(if (book.visibleToOtherApps) R.string.book_visible_short else R.string.book_hidden_short)
                    ListItem(
                        headlineContent = {
                            Text(
                                when (data.visibility) {
                                    Visibility.VISIBLE -> stringResource(R.string.visibility_always_visible)
                                    Visibility.HIDDEN -> stringResource(R.string.visibility_always_hidden)
                                    else -> stringResource(R.string.visibility_like_book, bookState)
                                },
                            )
                        },
                        supportingContent = {
                            Text(
                                stringResource(
                                    if (Visibility.effective(data.visibility, book.visibleToOtherApps)) R.string.visibility_effect_visible
                                    else R.string.visibility_effect_hidden,
                                ),
                            )
                        },
                        leadingContent = {
                            if (Visibility.effective(data.visibility, book.visibleToOtherApps)) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { chooseVisibility = true },
                    )
                }
            }

            if (current.state != "SYNCED") {
                Text(
                    stringResource(R.string.pending_upload),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_one_title, data?.displayName.orEmpty())) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        app.repository.delete(listOf(id))
                        onBack()
                    }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (chooseTarget) {
        BookPickerDialog(
            title = stringResource(R.string.move_title),
            books = books.filter { it.id != current?.bookId },
            onDismiss = { chooseTarget = false },
            onPick = { target ->
                chooseTarget = false
                scope.launch {
                    app.repository.move(listOf(id), target.id)
                    onBack()
                }
            },
        )
    }
    if (chooseVisibility && book != null) {
        val bookState = stringResource(if (book.visibleToOtherApps) R.string.book_visible_short else R.string.book_hidden_short)
        val options = listOf(
            null to stringResource(R.string.visibility_like_book, bookState),
            Visibility.VISIBLE to stringResource(R.string.visibility_always_visible),
            Visibility.HIDDEN to stringResource(R.string.visibility_always_hidden),
        )
        AlertDialog(
            onDismissRequest = { chooseVisibility = false },
            title = { Text(stringResource(R.string.section_visibility)) },
            text = {
                Column {
                    for ((value, label) in options) {
                        ListItem(
                            headlineContent = { Text(label) },
                            leadingContent = { RadioButton(selected = data?.visibility == value, onClick = null) },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth().clickable {
                                chooseVisibility = false
                                if (value == Visibility.VISIBLE && !app.mirror.hasPermission()) {
                                    // Showing a contact to other apps needs access to the Android contact store.
                                    contactsPermission.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
                                } else {
                                    scope.launch { app.repository.setContactVisibility(id, value) }
                                }
                            },
                        )
                    }
                    Text(stringResource(R.string.visibility_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { chooseVisibility = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (chooseSim) {
        SimChoiceDialog(
            title = stringResource(R.string.sim_for_contact),
            noneLabel = stringResource(R.string.sim_like_book),
            selected = current?.sim,
            onDismiss = { chooseSim = false },
            onPick = { sim ->
                chooseSim = false
                scope.launch { app.repository.setContactSim(id, sim) }
            },
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, text: String, label: String, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(text) },
        supportingContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

/** Lets the user choose one of the SIM cards or „none“. */
@Composable
fun SimChoiceDialog(title: String, noneLabel: String, selected: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    val context = LocalContext.current
    val sims = remember { Sims.available(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                val options = listOf<Pair<String?, String>>(null to noneLabel) + sims.map { it.id to it.label }
                for ((id, label) in options) {
                    ListItem(
                        headlineContent = { Text(label) },
                        leadingContent = {
                            androidx.compose.material3.RadioButton(selected = selected == id || (id == null && sims.none { it.id == selected }), onClick = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().clickable { onPick(id) },
                    )
                }
                if (sims.isEmpty()) {
                    Text(stringResource(R.string.sim_none_found), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
