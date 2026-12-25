package de.timompf.secretcontacts.ui.contacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.data.SyncStatus
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.data.db.ContactRow
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.BookTabs
import de.timompf.secretcontacts.ui.common.EmptyState
import de.timompf.secretcontacts.ui.common.TabPage
import de.timompf.secretcontacts.ui.common.VisibilityIcon
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.common.rememberCaller
import de.timompf.secretcontacts.ui.common.sortedPartStart
import de.timompf.secretcontacts.ui.common.tabOrder
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import de.timompf.secretcontacts.ui.theme.World
import de.timompf.secretcontacts.ui.theme.frameColor
import de.timompf.secretcontacts.ui.theme.onFrameColor
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The books are tabs: light for books other apps can see, dark for hidden ones. The search goes through all
 * books at once. [onWorldChange] tells the navigation bar which world is on screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
/** [rows] and [bookList] come from outside, so that the list is complete at once when the user returns to it. */
@Composable
fun ContactListScreen(
    app: App,
    rows: List<ContactRow>,
    bookList: List<BookEntity>,
    onOpen: (Long) -> Unit,
    onNew: (Long) -> Unit,
    onWorldChange: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val books = remember(bookList) { tabOrder(bookList) }
    val status by app.repository.status.collectAsStateWithLifecycle(initialValue = SyncStatus())
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0L) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTarget by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(app.prefs.sortMode) }
    var sortMenu by remember { mutableStateOf(false) }
    val hasServer = remember { app.repository.account() != null }
    val caller = rememberCaller()

    val bookById = remember(books) { books.associateBy { it.id } }
    val book = bookById[tab] ?: books.firstOrNull()
    val counts = remember(rows) { rows.groupingBy { it.bookId }.eachCount() }
    val needle = query.trim().lowercase(Locale.ROOT)
    val digits = needle.filter(Char::isDigit)
    val searching = needle.isNotEmpty()
    // Search results come from all books and lie on neutral, light ground.
    val hidden = !searching && book != null && !book.visibleToOtherApps
    LaunchedEffect(hidden) { onWorldChange(hidden) }

    val shown = remember(rows, book?.id, needle, sortMode) {
        val filtered = rows.filter { row ->
            if (searching) row.searchText.contains(needle) || (digits.length >= 3 && row.searchText.contains(digits))
            else row.bookId == book?.id
        }
        val sorted = when (sortMode) {
            "FIRST" -> filtered.sortedBy { it.sortKeyGiven }
            "ORG" -> filtered.sortedWith(compareBy({ it.organization.isBlank() }, { it.organization.lowercase(Locale.ROOT) }, { it.sortKey }))
            "RECENT" -> filtered.sortedByDescending { it.id }
            else -> filtered
        }
        var last = ""
        sorted.map { row ->
            val letter = letterOf(row, sortMode)
            ListEntry(row, letter.takeIf { it != last }.orEmpty()).also { last = letter }
        }
    }

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun call(row: ContactRow) {
        scope.launch {
            val loaded = app.repository.load(row.id)
            val number = loaded?.data?.phones?.firstOrNull()?.value
            if (number != null) caller.call(number, loaded.entity.sim, bookById[row.bookId]?.defaultSim) else onOpen(row.id)
        }
    }

    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    BackHandler(enabled = selection.isEmpty() && query.isNotEmpty()) { query = "" }

    val frame = frameColor()
    Column(Modifier.fillMaxSize().background(frame).statusBarsPadding()) {
        CompositionLocalProvider(LocalContentColor provides onFrameColor()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (selection.isNotEmpty()) {
                    IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cancel)) }
                    Text(stringResource(R.string.selected_count, selection.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (books.size > 1) {
                        IconButton(onClick = { chooseTarget = true }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = stringResource(R.string.move))
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete)) }
                } else {
                    World(hidden) { SearchField(query, onChange = { query = it }, modifier = Modifier.weight(1f)) }
                    Box {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.Outlined.SortByAlpha, contentDescription = stringResource(R.string.sort))
                        }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            val modes = listOf("LAST" to R.string.sort_last, "FIRST" to R.string.sort_first, "ORG" to R.string.sort_org, "RECENT" to R.string.sort_recent)
                            for ((mode, label) in modes) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(label)) },
                                    leadingIcon = { RadioButton(selected = sortMode == mode, onClick = null) },
                                    onClick = {
                                        sortMode = mode
                                        app.prefs.sortMode = mode
                                        sortMenu = false
                                    },
                                )
                            }
                        }
                    }
                    if (hasServer) {
                        if (status.running) {
                            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                            }
                        } else {
                            IconButton(onClick = { scope.launch { app.repository.syncAll() } }) {
                                Icon(if (status.failed) Icons.Outlined.SyncProblem else Icons.Outlined.Sync, contentDescription = stringResource(R.string.sync_now))
                            }
                        }
                    }
                }
            }
        }

        if (status.failed && status.message != null) {
            WorldCard(hidden = false, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(
                    status.message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }

        if (!searching) {
            BookTabs(
                books,
                selectedId = book?.id ?: 0L,
                subtitle = { stringResource(if (it.visibleToOtherApps) R.string.tab_visible else R.string.tab_hidden, counts[it.id] ?: 0) },
                // A selection never spans books that are not on screen.
                onSelect = { tab = it.id; selection = emptySet() },
            )
        }

        TabPage(
            hidden = hidden,
            first = !searching && book != null && book.id == books.first().id,
            last = !searching && book != null && book.id == books.last().id,
            modifier = Modifier.weight(1f),
        ) {
            SystemBarIcons(top = frame, bottom = MaterialTheme.colorScheme.surface)
            Box(Modifier.fillMaxSize()) {
                if (shown.isEmpty()) {
                    EmptyState(
                        icon = if (searching) Icons.Outlined.Search else Icons.Outlined.People,
                        text = stringResource(
                            when {
                                searching -> R.string.empty_search
                                status.running -> R.string.empty_syncing
                                else -> R.string.empty_contacts
                            },
                        ),
                        modifier = Modifier.padding(top = 48.dp),
                    )
                } else {
                    val state = key(book?.id, searching) { rememberLazyListState() }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = state,
                        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(if (searching) 4.dp else 0.dp),
                    ) {
                        items(shown, key = { it.row.id }) { (row, letter) ->
                            val rowBook = bookById[row.bookId]
                            val rowHidden = rowBook != null && !Visibility.effective(row.visibility, rowBook.visibleToOtherApps)
                            val item: @Composable () -> Unit = {
                                ContactListItem(
                                    row = row,
                                    letter = if (searching) null else letter,
                                    // Inside a tab only the exceptions need a label, search results always name their book.
                                    label = when {
                                        searching -> rowBook?.name
                                        rowHidden != hidden -> ""
                                        else -> null
                                    },
                                    hidden = rowHidden,
                                    selected = row.id in selection,
                                    onClick = { if (selection.isNotEmpty()) toggle(row.id) else onOpen(row.id) },
                                    onLongClick = { toggle(row.id) },
                                    onCall = { call(row) },
                                )
                            }
                            if (searching) WorldCard(rowHidden, Modifier.padding(horizontal = 8.dp), content = item) else item()
                        }
                    }
                }
                if (selection.isEmpty() && !searching && book != null) {
                    ExtendedFloatingActionButton(
                        onClick = { onNew(book.id) },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).widthIn(max = 280.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.contact_new_in, book.name), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.delete_many_title, selection.size)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    val ids = selection
                    confirmDelete = false
                    selection = emptySet()
                    scope.launch { app.repository.delete(ids) }
                }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (chooseTarget) {
        BookPickerDialog(
            title = stringResource(R.string.move_title),
            books = books,
            onDismiss = { chooseTarget = false },
            onPick = { book ->
                val ids = selection
                chooseTarget = false
                selection = emptySet()
                scope.launch { app.repository.move(ids, book.id) }
            },
        )
    }
}

/** A row together with the letter beside it, empty when the row before has the same one. */
private data class ListEntry(val row: ContactRow, val letter: String)

/** Letter beside the first row for the chosen order; empty when the order has no letters. */
private fun letterOf(row: ContactRow, sortMode: String): String {
    val key = when (sortMode) {
        "RECENT" -> return ""
        "FIRST" -> row.sortKeyGiven
        "ORG" -> row.organization.lowercase(Locale.ROOT).ifBlank { return "–" }
        else -> row.sortKey
    }
    val first = key.firstOrNull() ?: return "#"
    return if (first.isLetter()) first.uppercase() else "#"
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.height(52.dp).clip(CircleShape).background(scheme.surface).padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            val hint = stringResource(R.string.search_hint)
            if (value.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics { })
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.search_clear), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * [letter] is null outside the alphabetical list. [label] is null when the row needs no label; otherwise the
 * visibility is written below the name, after the text of [label] if there is any.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactListItem(
    row: ContactRow,
    letter: String?,
    label: String?,
    hidden: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCall: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .heightIn(min = 60.dp)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (letter != null) {
            Text(letter, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.width(48.dp))
        } else {
            Spacer(Modifier.width(16.dp))
        }
        if (selected) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = scheme.onPrimaryContainer)
            }
        } else {
            Avatar(row.displayName)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            val start = sortedPartStart(row.displayName, row.sortKey)
            Text(
                buildAnnotatedString {
                    append(row.displayName)
                    if (start < row.displayName.length) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, row.displayName.length)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.organization.isNotBlank() && row.organization != row.displayName) {
                Text(row.organization, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (label != null) VisibilityLabel(hidden, prefix = label.ifEmpty { null })
        }
        if (!selected) {
            IconButton(onClick = onCall) {
                Icon(Icons.Outlined.Call, contentDescription = stringResource(R.string.call_name, row.displayName), tint = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun BookPickerDialog(title: String, books: List<BookEntity>, onDismiss: () -> Unit, onPick: (BookEntity) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                for (book in books) {
                    ListItem(
                        headlineContent = { Text(book.name) },
                        supportingContent = {
                            Text(stringResource(if (book.visibleToOtherApps) R.string.book_visible_short else R.string.book_hidden_short))
                        },
                        leadingContent = {
                            VisibilityIcon(!book.visibleToOtherApps, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.fillMaxWidth().clickable { onPick(book) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
