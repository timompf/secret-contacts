package de.timompf.secretcontacts.ui.contacts

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.calls.Dialer
import de.timompf.secretcontacts.calls.Sims
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.core.sim.SimResolver
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.LineRow
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.rememberCaller
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import de.timompf.secretcontacts.ui.theme.World
import de.timompf.secretcontacts.ui.theme.frameColor
import de.timompf.secretcontacts.ui.theme.worldBackground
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

/** A contact in the colors of its world: light when other apps can see it, dark when it is hidden. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContactDetailScreen(app: App, id: Long, onBack: () -> Unit, onEdit: () -> Unit, onDuplicates: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val entity by app.repository.observeContact(id).collectAsStateWithLifecycle(initialValue = null)
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val current = entity
    val data = remember(current?.vcard) { current?.let(app.repository::parse) }
    val book = books.firstOrNull { it.id == current?.bookId }
    val caller = rememberCaller()
    // The phone permission may be granted while the contact is open, for example with the first call.
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose { }
    }
    val hasPhone = remember(resumed) { Sims.hasPermission(context) }
    val sims = remember(resumed) { Sims.available(context) }
    val phonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        // After two refusals Android no longer asks. Then only the settings of the app help.
        val blocked = result.values.any { !it } &&
            (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE) == false
        if (blocked) {
            runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
        }
    }
    val region = remember { app.prefs.region() }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTarget by remember { mutableStateOf(false) }
    var chooseSim by remember { mutableStateOf(false) }
    var chooseNumberSim by remember { mutableStateOf<String?>(null) }
    val numberSims by remember(id) { app.repository.observeNumberSims(id) }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val duplicates by app.repository.duplicates.collectAsStateWithLifecycle(initialValue = emptyList())
    val duplicate = remember(duplicates, id) { duplicates.firstOrNull { id in it.ids } }
    var confirmVisible by remember { mutableStateOf<VisibilityChoice?>(null) }
    var waitingForPermission by remember { mutableStateOf<VisibilityChoice?>(null) }
    val contactsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val choice = waitingForPermission
        waitingForPermission = null
        if (choice != null && result.values.all { it }) scope.launch { app.repository.setContactVisibility(id, choice.value) }
    }

    if (current == null || data == null || book == null) {
        // The world is not known yet, so nothing is shown in the wrong colors.
        Box(Modifier.fillMaxSize().background(frameColor()))
        return
    }
    val hidden = !Visibility.effective(data.visibility, book.visibleToOtherApps)
    fun simOf(number: String) = numberSims[app.repository.matchKey(number)]
    fun call(number: String, forcePicker: Boolean = false) = caller.call(number, simOf(number), current.sim, book.defaultSim, forcePicker)
    // With a single number the SIM of the contact is all it takes, unless a choice from before is still in effect.
    val simPerNumber = sims.size > 1 && (data.phones.size > 1 || data.phones.any { simOf(it.value) != null })

    World(hidden) {
        val scheme = MaterialTheme.colorScheme
        Scaffold(
            containerColor = scheme.background,
            // The panel at the end reaches down to the edge of the screen.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back)) }
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { app.repository.setFavorite(listOf(id), !data.favorite) } }) {
                            Icon(
                                if (data.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = stringResource(if (data.favorite) R.string.favorite_remove else R.string.favorite_add),
                            )
                        }
                        IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.edit)) }
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.more)) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (books.size > 1) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.move)) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = null) },
                                    onClick = { menu = false; chooseTarget = true },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                                onClick = { menu = false; confirmDelete = true },
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = scheme.background,
                        scrolledContainerColor = scheme.background,
                        navigationIconContentColor = scheme.onBackground,
                        actionIconContentColor = scheme.onBackground,
                    ),
                )
            },
        ) { padding ->
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = maxHeight), verticalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Header(data.displayName, data.photo, data.organization.takeIf { it.isNotBlank() && it != data.displayName }, book.name, hidden)

                        // Main actions
                        val firstNumber = data.phones.firstOrNull()?.value
                        val firstMail = data.emails.firstOrNull()?.value
                        if (firstNumber != null || firstMail != null) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (firstNumber != null) {
                                    ActionTile(Icons.Outlined.Call, stringResource(R.string.call), main = true, modifier = Modifier.weight(1f)) {
                                        call(firstNumber)
                                    }
                                    ActionTile(Icons.AutoMirrored.Outlined.Message, stringResource(R.string.sms), main = false, modifier = Modifier.weight(1f)) {
                                        Dialer.sms(context, firstNumber)
                                    }
                                }
                                if (firstMail != null) {
                                    ActionTile(Icons.Outlined.Email, stringResource(R.string.section_email), main = false, modifier = Modifier.weight(1f)) {
                                        Dialer.email(context, firstMail)
                                    }
                                }
                            }
                        }

                        for (phone in data.phones) {
                            val pretty = PhoneNumbers.pretty(phone.value, region)
                            val ownSim = simOf(phone.value).takeIf { simPerNumber }
                            val type = typeLabel(phone.type)
                            LineRow(
                                icon = when (phone.type) {
                                    ValueType.WORK -> Icons.Outlined.WorkOutline
                                    ValueType.HOME -> Icons.Outlined.Home
                                    else -> Icons.Outlined.Call
                                },
                                title = pretty,
                                subtitle = if (ownSim == null) {
                                    type
                                } else {
                                    sims.firstOrNull { it.id == ownSim }?.let { stringResource(R.string.sim_number_uses, type, it.label) }
                                        ?: stringResource(R.string.sim_number_missing, type)
                                },
                                modifier = Modifier.combinedClickable(
                                    onClickLabel = stringResource(R.string.call),
                                    onLongClickLabel = stringResource(R.string.call_choose_sim).takeIf { sims.size > 1 },
                                    onClick = { call(phone.value) },
                                    onLongClick = { call(phone.value, forcePicker = true) },
                                ),
                            ) {
                                Row {
                                    if (simPerNumber) {
                                        IconButton(onClick = { chooseNumberSim = phone.value }) {
                                            Icon(
                                                if (ownSim == null) Icons.Outlined.SimCard else Icons.Filled.SimCard,
                                                contentDescription = stringResource(R.string.sim_for_number, pretty),
                                            )
                                        }
                                    }
                                    IconButton(onClick = { Dialer.sms(context, phone.value) }) {
                                        Icon(Icons.AutoMirrored.Outlined.Message, contentDescription = stringResource(R.string.sms_to, pretty))
                                    }
                                }
                            }
                        }
                        if (data.phones.isNotEmpty() && sims.size > 1) {
                            // The same rule as for the call itself, so that the line never promises another SIM.
                            val chosen = SimResolver.resolve(null, current.sim, book.defaultSim, sims.map { it.id })
                            val label = sims.firstOrNull { it.id == chosen }?.label
                            val simLabel = when {
                                label == null -> stringResource(R.string.sim_ask)
                                chosen == current.sim -> label
                                else -> stringResource(R.string.sim_from_book, label)
                            }
                            val simScope = if (simPerNumber && data.phones.any { simOf(it.value) != null }) R.string.sim_for_other_numbers else R.string.sim_for_contact
                            LineRow(Icons.Outlined.SimCard, simLabel, stringResource(simScope), Modifier.clickable { chooseSim = true }) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                            }
                        } else if (data.phones.isNotEmpty() && !hasPhone && Sims.hasSeveralSlots(context)) {
                            LineRow(
                                Icons.Outlined.SimCard,
                                stringResource(R.string.sim_choose),
                                stringResource(R.string.sim_needs_permission),
                                Modifier.clickable {
                                    phonePermission.launch(arrayOf(Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_PHONE_NUMBERS))
                                },
                            )
                        }
                        for (mail in data.emails) {
                            LineRow(Icons.Outlined.Email, mail.value, typeLabel(mail.type), Modifier.clickable { Dialer.email(context, mail.value) })
                        }
                        for (address in data.addresses) LineRow(Icons.Outlined.Place, address.formatted(), typeLabel(address.type))
                        data.birthday?.let { LineRow(Icons.Outlined.Cake, formatBirthday(it), stringResource(R.string.field_birthday)) }
                        if (data.organization.isNotBlank() && data.organization == data.displayName) {
                            LineRow(Icons.Outlined.Business, data.organization, stringResource(R.string.field_organization))
                        }
                        if (data.note.isNotBlank()) LineRow(Icons.AutoMirrored.Outlined.Notes, data.note, stringResource(R.string.field_note))
                        if (duplicate != null) {
                            LineRow(
                                Icons.Outlined.ContentCopy,
                                stringResource(if (duplicate.certain) R.string.duplicates_certain else R.string.duplicates_maybe),
                                stringResource(R.string.duplicate_row_sub),
                                Modifier.clickable(onClick = onDuplicates),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
                            }
                        }
                        if (current.state != "SYNCED" && !book.isLocal) {
                            LineRow(Icons.Outlined.CloudUpload, stringResource(R.string.pending_title), stringResource(R.string.pending_upload))
                        }
                        Spacer(Modifier.height(24.dp))
                    }

                    VisibilityPanel(hidden, data.visibility) { value ->
                        val visibleAfter = Visibility.effective(value, book.visibleToOtherApps)
                        when {
                            value == data.visibility -> Unit
                            // Other apps may copy the contact, so this step is always confirmed.
                            visibleAfter && hidden -> confirmVisible = VisibilityChoice(value)
                            else -> scope.launch { app.repository.setContactVisibility(id, value) }
                        }
                    }
                }
            }
            SystemBarIcons(top = scheme.background, bottom = worldBackground(!hidden))
        }
    }

    confirmVisible?.let { choice ->
        AlertDialog(
            onDismissRequest = { confirmVisible = null },
            title = { Text(stringResource(R.string.visible_confirm_title, data.displayName)) },
            text = { Text(stringResource(R.string.visible_contact_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmVisible = null
                    if (app.mirror.hasPermission()) {
                        scope.launch { app.repository.setContactVisibility(id, choice.value) }
                    } else {
                        // Showing a contact to other apps needs access to the Android contact store.
                        waitingForPermission = choice
                        contactsPermission.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
                    }
                }) { Text(stringResource(R.string.visible_confirm_yes)) }
            },
            dismissButton = { TextButton(onClick = { confirmVisible = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_one_title, data.displayName)) },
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
            books = books.filter { it.id != current.bookId },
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
    if (chooseSim) {
        SimChoiceDialog(
            title = stringResource(R.string.sim_for_contact),
            noneLabel = stringResource(R.string.sim_like_book),
            selected = current.sim,
            onDismiss = { chooseSim = false },
            onPick = { sim ->
                chooseSim = false
                scope.launch { app.repository.setContactSim(id, sim) }
            },
        )
    }
    chooseNumberSim?.let { number ->
        SimChoiceDialog(
            title = stringResource(R.string.sim_for_number, PhoneNumbers.pretty(number, region)),
            noneLabel = stringResource(R.string.sim_like_contact),
            selected = simOf(number),
            onDismiss = { chooseNumberSim = null },
            onPick = { sim ->
                chooseNumberSim = null
                scope.launch { app.repository.setNumberSim(id, number, sim) }
            },
        )
    }
}

/** Wraps the chosen override, because „like the book“ is stored as null. */
private class VisibilityChoice(val value: String?)

@Composable
private fun Header(name: String, photo: ByteArray?, organization: String?, bookName: String, hidden: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        val bitmap = remember(photo) { photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() } }
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(84.dp).clip(CircleShape))
        } else {
            Avatar(name, size = 84.dp)
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
            if (organization != null) {
                Text(organization, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            VisibilityLabel(hidden, Modifier.padding(top = 4.dp), prefix = bookName)
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, main: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = if (main) scheme.primaryContainer else scheme.surface,
        contentColor = if (main) scheme.onPrimaryContainer else scheme.onSurface,
        modifier = modifier.heightIn(min = 76.dp),
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            FixedSlotText { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/** Lies in the opposite world, so that the way to the other side is visible. */
@Composable
private fun VisibilityPanel(hidden: Boolean, selected: String?, onPick: (String?) -> Unit) {
    World(!hidden) {
        val scheme = MaterialTheme.colorScheme
        Surface(color = scheme.background, contentColor = scheme.onBackground, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp).navigationBarsPadding()) {
                Text(stringResource(R.string.visibility_question), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(if (hidden) R.string.visibility_effect_hidden else R.string.visibility_effect_visible),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp, bottom = 14.dp),
                )
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(scheme.outlineVariant).padding(4.dp).selectableGroup(),
                ) {
                    val options = listOf(
                        null to R.string.visibility_short_book,
                        Visibility.VISIBLE to R.string.visible,
                        Visibility.HIDDEN to R.string.hidden,
                    )
                    for ((value, label) in options) {
                        val active = value == selected
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (active) scheme.onBackground else Color.Transparent)
                                .selectable(active, role = Role.RadioButton) { onPick(value) }
                                .heightIn(min = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            FixedSlotText {
                                Text(
                                    stringResource(label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) scheme.background else scheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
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
            Column(Modifier.selectableGroup()) {
                val options = listOf<Pair<String?, String>>(null to noneLabel) + sims.map { it.id to it.label }
                for ((id, label) in options) {
                    ListItem(
                        headlineContent = { Text(label) },
                        leadingContent = {
                            RadioButton(selected = selected == id, onClick = null)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().selectable(selected == id, role = Role.RadioButton) { onPick(id) },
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
