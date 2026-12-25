package de.timompf.secretcontacts.ui.contacts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.LabeledValue
import de.timompf.secretcontacts.core.model.PostalAddress
import de.timompf.secretcontacts.core.model.ValueType
import de.timompf.secretcontacts.ui.common.SectionCard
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditScreen(app: App, contactId: Long?, initialBookId: Long?, initialNumber: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())

    var loaded by remember { mutableStateOf(contactId == null) }
    var uid by remember { mutableStateOf("") }
    var bookId by remember { mutableStateOf(initialBookId ?: 0L) }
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
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var bookMenu by remember { mutableStateOf(false) }

    LaunchedEffect(contactId) {
        if (contactId != null) {
            val existing = app.repository.load(contactId)
            if (existing == null) {
                onDone()
                return@LaunchedEffect
            }
            val d = existing.data
            uid = d.uid
            bookId = existing.entity.bookId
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
            loaded = true
        }
    }
    LaunchedEffect(books) {
        if (bookId == 0L && books.isNotEmpty()) bookId = books.first().id
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { photo = loadPhoto(context, uri) ?: photo }
    }

    fun save() {
        val birthdayIso = if (birthday.isBlank()) null else parseBirthdayInput(birthday)
        if (birthday.isNotBlank() && birthdayIso == null) {
            error = context.getString(R.string.error_birthday)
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
        )
        if (data.givenName.isEmpty() && data.familyName.isEmpty() && data.organization.isEmpty() && data.phones.isEmpty() && data.emails.isEmpty()) {
            error = context.getString(R.string.error_empty_contact)
            return
        }
        if (bookId == 0L) return
        saving = true
        scope.launch {
            try {
                app.repository.save(bookId, data, contactId)
                onDone()
            } catch (e: Exception) {
                error = e.message ?: context.getString(R.string.error_unknown)
                saving = false
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (contactId == null) R.string.contact_new else R.string.contact_edit)) },
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel)) }
                },
                actions = {
                    TextButton(onClick = ::save, enabled = loaded && !saving) { Text(stringResource(R.string.save)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (!loaded) {
            Box(Modifier.padding(padding).fillMaxSize())
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            // Photo
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val bitmap = remember(photo) { photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() } }
                Box(
                    Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).clickable {
                        pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (bitmap != null) {
                        Image(bitmap.asImageBitmap(), contentDescription = stringResource(R.string.photo_change), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = stringResource(R.string.photo_add), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (photo != null) {
                    TextButton(onClick = { photo = null }) { Text(stringResource(R.string.photo_remove)) }
                }
            }

            // Book (only for new contacts; existing ones are moved from the detail view)
            if (contactId == null && books.size > 1) {
                val current = books.firstOrNull { it.id == bookId }
                SectionCard(stringResource(R.string.field_book)) {
                    Box {
                        Row(
                            Modifier.fillMaxWidth().clickable { bookMenu = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(current?.name.orEmpty(), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(
                                stringResource(if (current?.visibleToOtherApps == true) R.string.book_visible_short else R.string.book_hidden_short),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = bookMenu, onDismissRequest = { bookMenu = false }) {
                            for (book in books) {
                                DropdownMenuItem(text = { Text(book.name) }, onClick = { bookId = book.id; bookMenu = false })
                            }
                        }
                    }
                }
            }

            SectionCard(stringResource(R.string.section_name)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(given, { given = it }, stringResource(R.string.field_given), capitalize = true)
                    Field(family, { family = it }, stringResource(R.string.field_family), capitalize = true)
                    Field(organization, { organization = it }, stringResource(R.string.field_organization), capitalize = true)
                }
            }

            SectionCard(stringResource(R.string.section_phone)) {
                for (phone in phones) {
                    ValueRow(phone, KeyboardType.Phone, listOf(ValueType.CELL, ValueType.HOME, ValueType.WORK, ValueType.OTHER), stringResource(R.string.field_number)) { phones.remove(phone) }
                }
                AddButton(stringResource(R.string.add_phone)) { phones.add(EditValue("", ValueType.CELL)) }
            }

            SectionCard(stringResource(R.string.section_email)) {
                for (mail in emails) {
                    ValueRow(mail, KeyboardType.Email, listOf(ValueType.HOME, ValueType.WORK, ValueType.OTHER), stringResource(R.string.field_email)) { emails.remove(mail) }
                }
                AddButton(stringResource(R.string.add_email)) { emails.add(EditValue("", ValueType.HOME)) }
            }

            SectionCard(stringResource(R.string.section_address)) {
                for (address in addresses) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TypeMenu(address.type, listOf(ValueType.HOME, ValueType.WORK, ValueType.OTHER)) { address.type = it }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { addresses.remove(address) }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Field(address.street, { address.street = it }, stringResource(R.string.field_street), capitalize = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Field(address.postalCode, { address.postalCode = it }, stringResource(R.string.field_postal_code), modifier = Modifier.width(120.dp))
                            Field(address.city, { address.city = it }, stringResource(R.string.field_city), capitalize = true, modifier = Modifier.weight(1f))
                        }
                        Field(address.country, { address.country = it }, stringResource(R.string.field_country), capitalize = true)
                    }
                }
                AddButton(stringResource(R.string.add_address)) { addresses.add(EditAddress(PostalAddress())) }
            }

            SectionCard(stringResource(R.string.section_more)) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(birthday, { birthday = it }, stringResource(R.string.field_birthday_input), keyboard = KeyboardType.Number)
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(stringResource(R.string.field_note)) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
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
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboard,
            capitalization = if (capitalize) KeyboardCapitalization.Words else KeyboardCapitalization.None,
        ),
        modifier = modifier,
    )
}

@Composable
private fun ValueRow(item: EditValue, keyboard: KeyboardType, types: List<String>, label: String, onRemove: () -> Unit) {
    Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Field(item.value, { item.value = it }, label, modifier = Modifier.weight(1f), keyboard = keyboard)
        TypeMenu(item.type, types) { item.type = it }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TypeMenu(type: String, types: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) { Text(typeLabel(type)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (t in types) {
                DropdownMenuItem(text = { Text(typeLabel(t)) }, onClick = { onPick(t); open = false })
            }
        }
    }
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.padding(horizontal = 8.dp)) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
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
