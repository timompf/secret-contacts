package de.timompf.secretcontacts.ui.duplicates

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.model.ContactData
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.core.phone.PhoneNumbers
import de.timompf.secretcontacts.data.LoadedContact
import de.timompf.secretcontacts.ui.common.ErrorText
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.PrimaryButton
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.contacts.formatBirthday
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import kotlinx.coroutines.launch

/**
 * Puts the contacts of one group next to each other and shows what they become. The result stands above the button,
 * in the world it will belong to, so that nothing is merged unseen. [onMerged] gets the id of the new contact.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateReviewScreen(app: App, contactId: Long, onMerged: (Long) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val region = remember { app.prefs.region() }
    val bookById = remember(books) { books.associateBy { it.id } }
    fun visibleBook(id: Long) = bookById[id]?.visibleToOtherApps == true
    fun hidden(c: LoadedContact) = !Visibility.effective(c.data.visibility, visibleBook(c.entity.bookId))

    var contacts by remember { mutableStateOf<List<LoadedContact>?>(null) }
    var load by remember { mutableIntStateOf(0) }
    var excluded by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var chosenName by remember { mutableStateOf<String?>(null) }
    var chosenBook by remember { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(load) {
        // After a change the contact the group was opened with may be gone, but the others are still there.
        val ids = listOf(contactId) + contacts.orEmpty().map { it.entity.id }
        val found = ids.firstNotNullOfOrNull { id -> app.repository.duplicateGroup(id).takeIf { it.size > 1 } }
        if (found == null) {
            Toast.makeText(context, R.string.merge_gone, Toast.LENGTH_LONG).show()
            onBack()
        } else {
            contacts = found
        }
    }

    val scheme = MaterialTheme.colorScheme
    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { FixedSlotText { Text(stringResource(R.string.merge_title), modifier = Modifier.semantics { heading() }) } },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background, scrolledContainerColor = scheme.background),
            )
        },
    ) { padding ->
        SystemBarIcons(top = scheme.background, bottom = scheme.background)
        val all = contacts
        if (all == null || books.isEmpty()) return@Scaffold

        val members = all.filter { it.entity.id !in excluded }
        // Hidden contacts first, then the one that knows most: its book and its values are the suggestion.
        val ranked = members.sortedWith(compareByDescending<LoadedContact> { hidden(it) }.thenByDescending { it.data.phones.size + it.data.emails.size })
        val kept = ranked.firstOrNull { it.entity.bookId == chosenBook } ?: ranked.firstOrNull()
        val ordered = listOfNotNull(kept) + ranked.filter { it !== kept }
        val names = ordered.map { it.data.displayName }.distinct()
        val name = chosenName?.takeIf { it in names } ?: names.maxWithOrNull(compareBy({ n -> n.count { it == ' ' } }, { it.length }))
        val bookIds = members.map { it.entity.bookId }.distinct()
        val result = remember(ordered.map { it.entity.id to it.entity.contentHash }, name, bookById) {
            if (ordered.size < 2) null else app.repository.mergedData(ordered, ordered.indexOfFirst { it.data.displayName == name }, ::visibleBook)
        }

        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (all.size > 2) {
                Text(stringResource(R.string.merge_pick_hint), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 12.dp))
            }
            for (contact in all) {
                val id = contact.entity.id
                EntryCard(
                    data = contact.data,
                    hidden = hidden(contact),
                    bookName = bookById[contact.entity.bookId]?.name,
                    region = region,
                    // With two contacts there is nothing to choose.
                    included = if (all.size > 2) id !in excluded else null,
                    onInclude = { on -> excluded = if (on) excluded - id else excluded + id },
                )
            }

            if (names.size > 1) {
                Choice(stringResource(R.string.merge_name), names, name, label = { it }) { chosenName = it }
            }
            if (bookIds.size > 1) {
                Choice(
                    stringResource(R.string.merge_book),
                    bookIds,
                    kept?.entity?.bookId,
                    label = { bookById[it]?.name.orEmpty() },
                ) { chosenBook = it }
            }

            SectionTitle(stringResource(R.string.merge_result))
            if (result == null || kept == null) {
                Text(
                    stringResource(R.string.merge_need_two),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            } else {
                val resultHidden = !Visibility.effective(result.visibility, visibleBook(kept.entity.bookId))
                WorldCard(resultHidden, shape = RoundedCornerShape(26.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val bitmap = remember(result.photo) { result.photo?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size) }.getOrNull() } }
                            if (bitmap != null) {
                                Image(bitmap.asImageBitmap(), contentDescription = stringResource(R.string.merge_photo), contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(CircleShape))
                                Spacer(Modifier.width(14.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(result.displayName, style = MaterialTheme.typography.headlineSmall)
                                VisibilityLabel(resultHidden, prefix = bookById[kept.entity.bookId]?.name)
                            }
                        }
                        Values(result, region, note = true)
                        val muted = MaterialTheme.colorScheme.onSurfaceVariant
                        if (members.mapNotNull { it.data.photo?.contentHashCode() }.distinct().size > 1) {
                            Text(stringResource(R.string.merge_one_photo), style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(top = 10.dp))
                        }
                        if (resultHidden && members.any { !hidden(it) }) {
                            Text(stringResource(R.string.merge_becomes_hidden), style = MaterialTheme.typography.bodyMedium, color = muted, modifier = Modifier.padding(top = 10.dp))
                        }
                    }
                }
                val onServer = members.any { it.entity.href != null }
                Text(
                    stringResource(if (onServer) R.string.merge_effect_server else R.string.merge_effect, members.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }

            // Next to the button, so that it is in view when merging was refused.
            ErrorText(error, Modifier.padding(horizontal = 12.dp))
            PrimaryButton(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val merged = app.repository.mergeContacts(ordered, ordered.indexOfFirst { it.data.displayName == name })
                            if (merged != null) {
                                Toast.makeText(context, R.string.merge_done, Toast.LENGTH_SHORT).show()
                                onMerged(merged)
                            } else {
                                error = context.getString(R.string.merge_changed)
                                load++
                                busy = false
                            }
                        } catch (e: Exception) {
                            error = context.getString(R.string.error_unknown)
                            busy = false
                        }
                    }
                },
                enabled = !busy && result != null,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) { Text(stringResource(R.string.merge_button)) }
            TextButton(
                onClick = {
                    app.repository.dismissDuplicates(all.map { it.data.uid })
                    Toast.makeText(context, R.string.merge_dismissed, Toast.LENGTH_SHORT).show()
                    onBack()
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.merge_not_same)) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp).semantics { heading() })
}

/** One of the contacts as it is now. [included] is null when it cannot be left out. */
@Composable
private fun EntryCard(data: ContactData, hidden: Boolean, bookName: String?, region: String, included: Boolean?, onInclude: (Boolean) -> Unit) {
    WorldCard(hidden) {
        Row(
            Modifier
                .then(if (included == null) Modifier.semantics(mergeDescendants = true) { } else Modifier.toggleable(included, role = Role.Checkbox, onValueChange = onInclude))
                .heightIn(min = 60.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (included != null) {
                val scheme = MaterialTheme.colorScheme
                Checkbox(
                    checked = included,
                    onCheckedChange = null,
                    colors = CheckboxDefaults.colors(checkedColor = scheme.primaryContainer, checkmarkColor = scheme.onPrimaryContainer, uncheckedColor = scheme.onSurfaceVariant),
                )
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(data.displayName, style = MaterialTheme.typography.titleMedium)
                VisibilityLabel(hidden, prefix = bookName)
                Values(data, region, note = false)
            }
        }
    }
}

/** What the contacts are compared by, one value per line. */
@Composable
private fun ColumnScope.Values(data: ContactData, region: String, note: Boolean) {
    val lines = buildList {
        data.phones.mapTo(this) { PhoneNumbers.pretty(it.value, region) }
        data.emails.mapTo(this) { it.value }
        if (data.organization.isNotBlank() && data.organization != data.displayName) add(data.organization)
        data.addresses.mapTo(this) { it.formatted().replace("\n", ", ") }
        data.birthday?.let { add(stringResource(R.string.field_birthday) + ": " + formatBirthday(it)) }
        if (note && data.note.isNotBlank()) add(data.note)
    }
    if (lines.isEmpty()) return
    Spacer(Modifier.height(6.dp))
    for (line in lines) Text(line, style = MaterialTheme.typography.bodyLarge)
}

@Composable
private fun <T> Choice(title: String, options: List<T>, selected: T?, label: (T) -> String, onPick: (T) -> Unit) {
    SectionTitle(title)
    Column(Modifier.selectableGroup()) {
        for (option in options) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).selectable(option == selected, role = Role.RadioButton) { onPick(option) }.heightIn(min = 48.dp).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Spacer(Modifier.width(14.dp))
                Text(label(option), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
