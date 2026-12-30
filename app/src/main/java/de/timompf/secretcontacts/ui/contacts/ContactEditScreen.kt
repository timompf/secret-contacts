package de.timompf.secretcontacts.ui.contacts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.data.LoadedContact
import de.timompf.secretcontacts.ui.common.BookTabs
import de.timompf.secretcontacts.ui.common.ErrorText
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.FormField
import de.timompf.secretcontacts.ui.common.PrimaryButton
import de.timompf.secretcontacts.ui.common.TabPage
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.largeFont
import de.timompf.secretcontacts.ui.common.tabOrder
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import de.timompf.secretcontacts.ui.theme.frameColor
import de.timompf.secretcontacts.ui.theme.onFrameColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private class EditValue(value: String, type: String) {
    var value by mutableStateOf(value)
    var type by mutableStateOf(type)
}

private class EditAddress(a: PostalAddress) {
    var street by mutableStateOf(a.street)
    var postalCode by mutableStateOf(a.postalCode)
    var city by mutableStateOf(a.city)
    var country by mutableStateOf(a.country)
    var type by mutableStateOf(a.type)
}

/** `17.05.1990` or `17.05.` → ISO form used in the vCard. Null when the text is not a date. */
fun parseBirthdayInput(text: String): String? {
    val m = Regex("^\\s*(\\d{1,2})\\.\\s*(\\d{1,2})\\.\\s*(\\d{4})?\\s*$").matchEntire(text) ?: return null
    val day = m.groupValues[1].toInt()
    val month = m.groupValues[2].toInt()
    if (day !in 1..31 || month !in 1..12) return null
    val year = m.groupValues[3]
    return if (year.isEmpty()) "--%02d-%02d".format(month, day) else "%s-%02d-%02d".format(year, month, day)
}

@Composable
fun ContactEditScreen(app: App, contactId: Long?, initialBookId: Long?, initialNumber: String, onDone: (moved: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bookList by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val books = remember(bookList) { tabOrder(bookList) }

    var loaded by remember { mutableStateOf(contactId == null) }
    var uid by remember { mutableStateOf("") }
    var bookId by remember { mutableStateOf(initialBookId ?: 0L) }
    /** Book of an existing contact when the view was opened; another [bookId] moves the contact on saving. */
    var originalBookId by remember { mutableStateOf<Long?>(null) }
    var given by remember { mutableStateOf("") }
    var family by remember { mutableStateOf("") }
    var organization by remember { mutableStateOf("") }
    val phones = remember { mutableStateListOf(EditValue(initialNumber, ValueType.CELL)) }
    val emails = remember { mutableStateListOf<EditValue>() }
    val addresses = remember { mutableStateListOf<EditAddress>() }
    var birthday by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<ByteArray?>(null) }
    var visibility by remember { mutableStateOf<String?>(null) }
    var favorite by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var birthdayError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    /** Contacts that may be the same as the new one, shown before it is saved. */
    var similar by remember { mutableStateOf<List<LoadedContact>>(emptyList()) }
    var confirmDiscard by remember { mutableStateOf(false) }

    /** Everything the user can change here, to notice unsaved changes. */
    fun input(): List<Any?> = listOf(
        given, family, organization, birthday, note, photo,
        // Empty lines are not saved, so they are no change either.
        phones.filter { it.value.isNotBlank() }.map { it.value to it.type },
        emails.filter { it.value.isNotBlank() }.map { it.value to it.type },
        addresses.map { listOf(it.street, it.postalCode, it.city, it.country) to it.type }.filter { (lines, _) -> lines.any(String::isNotBlank) },
    )
    var savedInput by remember { mutableStateOf(input()) }
    val changed = loaded && (input() != savedInput || (originalBookId != null && bookId != originalBookId))
    fun close() {
        when {
            // Leaving now would cut off the saving halfway.
            saving -> Unit
            changed -> confirmDiscard = true
            else -> onDone(false)
        }
    }
    BackHandler(enabled = changed || saving) { close() }

    LaunchedEffect(contactId) {
        if (contactId != null) {
            val existing = app.repository.load(contactId)
            if (existing == null) {
                onDone(false)
                return@LaunchedEffect
            }
            val d = existing.data
            uid = d.uid
            bookId = existing.entity.bookId
            originalBookId = existing.entity.bookId
            given = d.givenName
            family = d.familyName
            organization = d.organization
            phones.clear()
            phones.addAll(d.phones.map { EditValue(it.value, it.type) })
            emails.addAll(d.emails.map { EditValue(it.value, it.type) })
            addresses.addAll(d.addresses.map(::EditAddress))
            birthday = d.birthday?.let(::formatBirthday).orEmpty()
            note = d.note
            photo = d.photo
            visibility = d.visibility
            favorite = d.favorite
            savedInput = input()
            loaded = true
        }
    }
    LaunchedEffect(books) {
        if (contactId == null && bookId == 0L && books.isNotEmpty()) bookId = tabOrder(books).first().id
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = loadPhoto(context, uri) ?: photo }
    }

    fun save(evenIfSimilar: Boolean = false) {
        val birthdayIso = if (birthday.isBlank()) null else parseBirthdayInput(birthday)
        if (birthday.isNotBlank() && birthdayIso == null) {
            birthdayError = context.getString(R.string.error_birthday)
            error = birthdayError
            return
        }
        val data = ContactData(
            uid = uid,
            givenName = given.trim(),
            familyName = family.trim(),
            organization = organization.trim(),
            phones = phones.filter { it.value.isNotBlank() }.map { LabeledValue(it.value.trim(), it.type) },
            emails = emails.filter { it.value.isNotBlank() }.map { LabeledValue(it.value.trim(), it.type) },
            addresses = addresses.map { PostalAddress(it.street.trim(), it.postalCode.trim(), it.city.trim(), it.country.trim(), it.type) }.filterNot { it.isBlank },
            birthday = birthdayIso,
            note = note.trim(),
            photo = photo,
            visibility = visibility,
            favorite = favorite,
        )
        if (data.givenName.isEmpty() && data.familyName.isEmpty() && data.organization.isEmpty() && data.phones.isEmpty() && data.emails.isEmpty()) {
            error = context.getString(R.string.error_empty_contact)
            return
        }
        if (bookId == 0L) return
        saving = true
        scope.launch {
            try {
                if (contactId == null && !evenIfSimilar) {
                    similar = app.repository.duplicatesOf(data)
                    if (similar.isNotEmpty()) {
                        saving = false
                        return@launch
                    }
                }
                val original = originalBookId
                app.repository.save(original ?: bookId, data, contactId)
                val moved = contactId != null && original != null && original != bookId
                if (moved) app.repository.move(listOf(contactId!!), bookId)
                onDone(moved)
            } catch (e: Exception) {
                error = e.message ?: context.getString(R.string.error_unknown)
                saving = false
            }
        }
    }

    val book = books.firstOrNull { it.id == bookId }
    val frame = frameColor()
    if (!loaded || book == null) {
        Box(Modifier.fillMaxSize().background(frame))
        return
    }
    val hidden = !Visibility.effective(visibility, book.visibleToOtherApps)

    Column(Modifier.fillMaxSize().background(frame).statusBarsPadding()) {
        CompositionLocalProvider(LocalContentColor provides onFrameColor()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::close) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cancel)) }
                Box(Modifier.weight(1f)) {
                    FixedSlotText {
                        Text(
                            stringResource(if (contactId == null) R.string.contact_new else R.string.contact_edit),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }
                PrimaryButton(onClick = { save() }, enabled = !saving) { FixedSlotText { Text(stringResource(R.string.save)) } }
            }
        }
        BookTabs(
            books,
            selectedId = { bookId },
            subtitle = {
                stringResource(
                    when {
                        originalBookId != null && it.id == originalBookId -> R.string.edit_tab_current
                        originalBookId != null -> R.string.edit_tab_move
                        it.visibleToOtherApps -> R.string.visible
                        else -> R.string.hidden
                    },
                )
            },
            onSelect = { bookId = it.id },
        )
        // The page always has the color of its tab. A contact that differs from its book says so in words.
        TabPage(
            hidden = !book.visibleToOtherApps,
            first = book.id == books.first().id,
            last = book.id == books.last().id,
            modifier = Modifier.weight(1f),
        ) {
            SystemBarIcons(top = frame, bottom = MaterialTheme.colorScheme.background)
            Column(Modifier.fillMaxSize()) {
                // Stays in view, wherever the form is scrolled to.
                ErrorText(error, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
                Column(
                    Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Spacer(Modifier.height(8.dp))
                    if (hidden == book.visibleToOtherApps) VisibilityLabel(hidden, prefix = stringResource(R.string.contact_differs))

                    PhotoRow(photo, onPick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, onRemove = { photo = null })

                    Field(given, { given = it }, stringResource(R.string.field_given), capitalize = true)
                    Field(family, { family = it }, stringResource(R.string.field_family), capitalize = true)
                    Field(organization, { organization = it }, stringResource(R.string.field_organization), capitalize = true)

                    Spacer(Modifier.height(8.dp))
                    for (phone in phones) {
                        ValueRow(phone, KeyboardType.Phone, listOf(ValueType.CELL, ValueType.HOME, ValueType.WORK, ValueType.OTHER), stringResource(R.string.field_number)) { phones.remove(phone) }
                    }
                    AddButton(stringResource(R.string.add_phone)) { phones.add(EditValue("", ValueType.CELL)) }

                    for (mail in emails) {
                        ValueRow(mail, KeyboardType.Email, listOf(ValueType.HOME, ValueType.WORK, ValueType.OTHER), stringResource(R.string.field_email)) { emails.remove(mail) }
                    }
                    AddButton(stringResource(R.string.add_email)) { emails.add(EditValue("", ValueType.HOME)) }

                    for (address in addresses) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.section_address), style = MaterialTheme.typography.titleSmall)
                            TypeMenu(address.type, listOf(ValueType.HOME, ValueType.WORK, ValueType.OTHER)) { address.type = it }
                            Spacer(Modifier.weight(1f))
                            RemoveButton(stringResource(R.string.remove_what, stringResource(R.string.section_address))) { addresses.remove(address) }
                        }
                        Field(address.street, { address.street = it }, stringResource(R.string.field_street), capitalize = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field(address.postalCode, { address.postalCode = it }, stringResource(R.string.field_postal_code), modifier = Modifier.width(120.dp))
                            Field(address.city, { address.city = it }, stringResource(R.string.field_city), capitalize = true, modifier = Modifier.weight(1f))
                        }
                        Field(address.country, { address.country = it }, stringResource(R.string.field_country), capitalize = true)
                    }
                    AddButton(stringResource(R.string.add_address)) { addresses.add(EditAddress(PostalAddress())) }

                    Field(
                        birthday,
                        {
                            birthday = it
                            if (birthdayError != null) {
                                birthdayError = null
                                error = null
                            }
                        },
                        stringResource(R.string.field_birthday_input),
                        keyboard = KeyboardType.Number,
                        error = birthdayError,
                    )
                    FormField(note, { note = it }, stringResource(R.string.field_note), singleLine = false, minLines = 3)
                    Spacer(Modifier.navigationBarsPadding().height(24.dp))
                }
            }
        }
    }

    if (similar.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { similar = emptyList() },
            title = { Text(stringResource(R.string.create_duplicate_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.create_duplicate_text))
                    for (contact in similar) {
                        val itsBook = books.firstOrNull { it.id == contact.entity.bookId }
                        Column {
                            Text(contact.data.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            VisibilityLabel(!Visibility.effective(contact.data.visibility, itsBook?.visibleToOtherApps == true), prefix = itsBook?.name)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    similar = emptyList()
                    save(evenIfSimilar = true)
                }) { Text(stringResource(R.string.create_duplicate_save)) }
            },
            dismissButton = { TextButton(onClick = { similar = emptyList() }) { Text(stringResource(R.string.discard_keep)) } },
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onDone(false)
                }) { Text(stringResource(R.string.discard), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.discard_keep)) } },
        )
    }
}

@Composable
private fun PhotoRow(photo: ByteArray?, onPick: () -> Unit, onRemove: () -> Unit) {
    val bitmap = remember(photo) { photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onPick) { Text(stringResource(if (photo == null) R.string.photo_add else R.string.photo_change)) }
        if (photo != null) RemoveButton(stringResource(R.string.photo_remove), onRemove)
    }
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboard: KeyboardType = KeyboardType.Text,
    capitalize: Boolean = false,
    error: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    FormField(
        value = value,
        onChange = onChange,
        label = label,
        modifier = modifier,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        error = error,
        trailing = trailing,
    )
}

@Composable
private fun ValueRow(item: EditValue, keyboard: KeyboardType, types: List<String>, label: String, onRemove: () -> Unit) {
    val controls = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeMenu(item.type, types) { item.type = it }
            RemoveButton(stringResource(R.string.remove_what, label), onRemove)
        }
    }
    if (largeFont()) {
        Column(horizontalAlignment = Alignment.End) {
            Field(item.value, { item.value = it }, label, keyboard = keyboard)
            controls()
        }
    } else {
        Field(item.value, { item.value = it }, label, keyboard = keyboard, trailing = controls)
    }
}

@Composable
private fun RemoveButton(description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.Close, contentDescription = description, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TypeMenu(type: String, types: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        val description = stringResource(R.string.type_is, typeLabel(type))
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = description }) { Text(typeLabel(type)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (t in types) {
                DropdownMenuItem(text = { Text(typeLabel(t)) }, modifier = Modifier.semantics { selected = t == type }, onClick = { onPick(t); open = false })
            }
        }
    }
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 4.dp), modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label)
    }
}

/** Reads a picked image and shrinks it to at most 720 px, so that vCards stay small. */
private suspend fun loadPhoto(context: Context, uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1440) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null
        val side = minOf(decoded.width, decoded.height)
        val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
        val target = minOf(side, 720)
        val scaled = if (target == side) square else Bitmap.createScaledBitmap(square, target, target, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        out.toByteArray()
    } catch (e: Exception) {
        null
    }
}
