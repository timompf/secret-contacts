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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.data.SyncStatus
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.data.db.ContactRow
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.EmptyState
import de.timompf.secretcontacts.ui.common.rememberCaller
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ContactListScreen(app: App, onOpen: (Long) -> Unit, onNew: (Long) -> Unit) {
    val scope = rememberCoroutineScope()
    val rows by app.repository.rows.collectAsStateWithLifecycle(initialValue = emptyList())
    val books by app.repository.books.collectAsStateWithLifecycle(initialValue = emptyList())
    val status by app.repository.status.collectAsStateWithLifecycle(initialValue = SyncStatus())
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(0L) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTarget by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(app.prefs.sortMode) }
    var sortMenu by remember { mutableStateOf(false) }
    val hasServer = remember { app.repository.account() != null }
    val caller = rememberCaller()

    val bookById = remember(books) { books.associateBy { it.id } }
    val activeFilter = filter.takeIf { it in bookById }
    val needle = query.trim().lowercase(Locale.ROOT)
    val digits = needle.filter(Char::isDigit)
    val visible = remember(rows, activeFilter, needle, sortMode) {
        val filtered = rows.filter { row ->
            (activeFilter == null || row.bookId == activeFilter) &&
                (needle.isEmpty() || row.searchText.contains(needle) || (digits.length >= 3 && row.searchText.contains(digits)))
        }
        when (sortMode) {
            "FIRST" -> filtered.sortedBy { it.sortKeyGiven }
            "ORG" -> filtered.sortedWith(compareBy({ it.organization.isBlank() }, { it.organization.lowercase(Locale.ROOT) }, { it.sortKey }))
            "RECENT" -> filtered.sortedByDescending { it.id }
            else -> filtered
        }
    }

    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (selection.isNotEmpty()) {
                TopAppBar(
                    title = { Text(stringResource(R.string.selected_count, selection.size)) },
                    navigationIcon = {
                        IconButton(onClick = { selection = emptySet() }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cancel)) }
                    },
                    actions = {
                        if (books.size > 1) {
                            IconButton(onClick = { chooseTarget = true }) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = stringResource(R.string.move))
                            }
                        }
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete)) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.nav_contacts)) },
                    actions = {
                        IconButton(onClick = { sortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.sort), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        if (!hasServer) {
                            // Nothing to sync without a server.
                        } else if (status.running) {
                            CircularProgressIndicator(Modifier.padding(end = 14.dp).size(20.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = { scope.launch { app.repository.syncAll() } }) {
                                Icon(
                                    Icons.Filled.Sync,
                                    contentDescription = stringResource(R.string.sync_now),
                                    tint = if (status.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
            }
        },
        floatingActionButton = {
            if (selection.isEmpty() && books.isNotEmpty()) {
                FloatingActionButton(
                    onClick = { onNew(activeFilter ?: 0L) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.contact_new)) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SearchField(query, onChange = { query = it }, modifier = Modifier.padding(horizontal = 16.dp))
            if (books.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    item {
                        FilterChip(selected = activeFilter == null, onClick = { filter = 0L }, label = { Text(stringResource(R.string.filter_all)) })
                    }
                    items(books, key = { it.id }) { book ->
                        FilterChip(
                            selected = activeFilter == book.id,
                            onClick = { filter = if (activeFilter == book.id) 0L else book.id },
                            label = { Text(book.name) },
                            leadingIcon = if (!book.visibleToOtherApps) {
                                { Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.hidden), modifier = Modifier.size(16.dp)) }
                            } else null,
                        )
                    }
                }
            }
            if (status.failed && status.message != null) {
                Text(
                    status.message.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (visible.isEmpty()) {
                EmptyState(
                    icon = if (needle.isEmpty()) Icons.Filled.Contacts else Icons.Filled.Search,
                    text = stringResource(
                        when {
                            needle.isNotEmpty() -> R.string.empty_search
                            status.running -> R.string.empty_syncing
                            else -> R.string.empty_contacts
                        },
                    ),
                    modifier = Modifier.padding(top = 48.dp),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp)) {
                    var lastLetter = ""
                    for (row in visible) {
                        val letter = letterOf(row, sortMode)
                        if (letter.isNotEmpty() && letter != lastLetter) {
                            lastLetter = letter
                            item(key = "h-$letter-${row.id}") { LetterHeader(letter) }
                        }
                        item(key = row.id) {
                            ContactListItem(
                                row = row,
                                book = bookById[row.bookId],
                                showBook = books.size > 1 && activeFilter == null,
                                selected = row.id in selection,
                                onClick = {
                                    if (selection.isNotEmpty()) {
                                        selection = if (row.id in selection) selection - row.id else selection + row.id
                                    } else onOpen(row.id)
                                },
                                onLongClick = { selection = selection + row.id },
                                onCall = {
                                    scope.launch {
                                        val loaded = app.repository.load(row.id)
                                        val number = loaded?.data?.phones?.firstOrNull()?.value
                                        if (number != null) caller.call(number, loaded?.entity?.sim, bookById[row.bookId]?.defaultSim) else onOpen(row.id)
                                    }
                                },
                            )
                        }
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

/** Heading above a row for the chosen order; empty when the order has no headings. */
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
private fun LetterHeader(letter: String) {
    Text(
        letter,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, top = 12.dp, bottom = 4.dp),
    )
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(stringResource(R.string.search_hint), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onChange("") }) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_clear), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactListItem(
    row: ContactRow,
    book: BookEntity?,
    showBook: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCall: () -> Unit,
) {
    val hidden = book != null && !Visibility.effective(row.visibility, book.visibleToOtherApps)
    ListItem(
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = ListItemDefaults.colors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        ),
        leadingContent = {
            if (selected) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary) }
            } else {
                Avatar(row.displayName)
            }
        },
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(row.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (hidden) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = stringResource(R.string.hidden),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        },
        supportingContent = {
            val parts = listOfNotNull(
                row.organization.takeIf { it.isNotBlank() && it != row.displayName },
                book?.name?.takeIf { showBook },
            )
            if (parts.isNotEmpty()) {
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        trailingContent = {
            if (!selected) {
                IconButton(onClick = onCall) {
                    Icon(Icons.Filled.Call, contentDescription = stringResource(R.string.call), tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
    )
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
                            if (!book.visibleToOtherApps) Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            else Icon(Icons.Filled.Contacts, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
