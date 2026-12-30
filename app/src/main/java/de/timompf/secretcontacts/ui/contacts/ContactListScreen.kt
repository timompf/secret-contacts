package de.timompf.secretcontacts.ui.contacts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.stopScroll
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import de.timompf.secretcontacts.ui.common.ErrorText
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.TabPage
import de.timompf.secretcontacts.ui.common.VisibilityIcon
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.common.rememberCaller
import de.timompf.secretcontacts.ui.common.sortedPartStart
import de.timompf.secretcontacts.ui.common.tabOrder
import de.timompf.secretcontacts.ui.theme.SystemBarIcons
import de.timompf.secretcontacts.ui.theme.ListWorld
import de.timompf.secretcontacts.ui.theme.SplitWorld
import de.timompf.secretcontacts.ui.theme.World
import de.timompf.secretcontacts.ui.theme.WorldSplit
import de.timompf.secretcontacts.ui.theme.frameColor
import de.timompf.secretcontacts.ui.theme.onFrameColor
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The books are tabs: light for books other apps can see, dark for hidden ones. A tap on a tab or a swipe
 * sideways changes the book. The search goes through all books at once. [world] tells the navigation
 * bar which world is on screen. [rows] and [bookList] come from outside, so that the list is complete at once
 * when the user returns to it.
 */
@Composable
fun ContactListScreen(
    app: App,
    rows: List<ContactRow>,
    bookList: List<BookEntity>,
    onOpen: (Long) -> Unit,
    onNew: (Long) -> Unit,
    world: ListWorld,
) {
    val scope = rememberCoroutineScope()
    val books = remember(bookList) { tabOrder(bookList) }
    val status by app.repository.status.collectAsStateWithLifecycle(initialValue = SyncStatus())
    var query by rememberSaveable { mutableStateOf("") }
    // Changes in the middle of a swipe. Only effects and the tabs read it, so that the lists are not composed again then.
    var tab by rememberSaveable { mutableStateOf(0L) }
    var selection by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var chooseTarget by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(app.prefs.sortMode) }
    var sortMenu by remember { mutableStateOf(false) }
    val hasServer = remember { app.repository.account() != null }
    val caller = rememberCaller()

    val bookById = remember(books) { books.associateBy { it.id } }
    val counts = remember(rows) { rows.groupingBy { it.bookId }.eachCount() }
    val needle = query.trim().lowercase(Locale.ROOT)
    val digits = needle.filter(Char::isDigit)
    val searching = needle.isNotEmpty()
    val startPage = remember { books.indexOfFirst { it.id == tab }.coerceAtLeast(0) }
    val pager = rememberPagerState(initialPage = startPage) { books.size }
    val position = remember(pager) { { pager.currentPage + pager.currentPageOffsetFraction } }
    // Search results come from all books and lie on neutral, light ground.
    val split = remember(pager, books, searching) {
        { if (searching) WorldSplit.whole(false) else WorldSplit.at(position(), books.size) { !books[it].visibleToOtherApps } }
    }
    val hidden by remember(split) { derivedStateOf { split().hidden } }
    SideEffect { world.split = split }
    LaunchedEffect(books) {
        // The order changes when a book is shown or hidden. The open book stays open.
        val open = books.indexOfFirst { it.id == tab }
        if (open >= 0 && open != pager.currentPage) pager.scrollToPage(open)
        snapshotFlow { pager.targetPage }.collect { page ->
            val id = books.getOrNull(page)?.id ?: return@collect
            if (id != tab) {
                tab = id
                // A selection never spans books that are not on screen.
                selection = emptySet()
            }
        }
    }

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun call(row: ContactRow) {
        scope.launch {
            val loaded = app.repository.load(row.id)
            val number = loaded?.data?.phones?.firstOrNull()?.value
            if (number != null) {
                caller.call(number, loaded.numberSims[app.repository.matchKey(number)], loaded.entity.sim, bookById[row.bookId]?.defaultSim)
            } else {
                onOpen(row.id)
            }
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
                    Box(Modifier.weight(1f)) {
                        FixedSlotText {
                            Text(stringResource(R.string.selected_count, selection.size), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val allFavorites = rows.none { it.id in selection && !it.favorite }
                    IconButton(onClick = {
                        val ids = selection
                        selection = emptySet()
                        scope.launch { app.repository.setFavorite(ids, !allFavorites) }
                    }) {
                        Icon(
                            if (allFavorites) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = stringResource(if (allFavorites) R.string.favorite_remove else R.string.favorite_add),
                        )
                    }
                    if (books.size > 1) {
                        IconButton(onClick = { chooseTarget = true }) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = stringResource(R.string.move))
                        }
                    }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.delete)) }
                } else {
                    SearchField(query, onChange = { query = it }, split = split, modifier = Modifier.weight(1f))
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
                                    modifier = Modifier.semantics { selected = sortMode == mode },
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
                ErrorText(status.message, Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            }
        }

        if (!searching) {
            BookTabs(
                books,
                selectedId = { tab.takeIf(bookById::containsKey) ?: books.firstOrNull()?.id ?: 0L },
                subtitle = { stringResource(if (it.visibleToOtherApps) R.string.tab_visible else R.string.tab_hidden, counts[it.id] ?: 0) },
                onSelect = {
                    scope.launch {
                        // A swipe that is still running out would swallow the tap.
                        pager.stopScroll(MutatePriority.UserInput)
                        pager.animateScrollToPage(books.indexOf(it))
                    }
                },
                position = position,
            )
        }

        World(hidden) { SystemBarIcons(top = frame, bottom = MaterialTheme.colorScheme.surface) }

        /** Contacts of one book, or the results of the search when [pageBook] is null. */
        val list: @Composable (List<ListEntry>, BookEntity?) -> Unit = { entries, pageBook ->
            val pageHidden = pageBook != null && !pageBook.visibleToOtherApps
            Box(Modifier.fillMaxSize()) {
                if (entries.isEmpty()) {
                    EmptyState(
                        icon = if (pageBook == null) Icons.Outlined.Search else Icons.Outlined.People,
                        text = stringResource(
                            when {
                                pageBook == null -> R.string.empty_search
                                status.running -> R.string.empty_syncing
                                else -> R.string.empty_contacts
                            },
                        ),
                        modifier = Modifier.padding(top = 48.dp),
                    )
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(if (pageBook == null) 4.dp else 0.dp),
                    ) {
                        items(entries, key = { it.row.id }) { (row, letter) ->
                            val rowBook = bookById[row.bookId]
                            val rowHidden = rowBook != null && !Visibility.effective(row.visibility, rowBook.visibleToOtherApps)
                            val item: @Composable () -> Unit = {
                                ContactListItem(
                                    row = row,
                                    letter = if (pageBook == null) null else letter,
                                    // Inside a tab only the exceptions need a label, search results always name their book.
                                    label = when {
                                        pageBook == null -> rowBook?.name
                                        rowHidden != pageHidden -> ""
                                        else -> null
                                    },
                                    hidden = rowHidden,
                                    selected = row.id in selection,
                                    onClick = { if (selection.isNotEmpty()) toggle(row.id) else onOpen(row.id) },
                                    onLongClick = { toggle(row.id) },
                                    onCall = { call(row) },
                                )
                            }
                            if (pageBook == null) WorldCard(rowHidden, Modifier.padding(horizontal = 8.dp), content = item) else item()
                        }
                    }
                }
                if (selection.isEmpty() && pageBook != null) {
                    ExtendedFloatingActionButton(
                        onClick = { onNew(pageBook.id) },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).widthIn(max = 280.dp),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.contact_new_in, pageBook.name), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (searching || books.isEmpty()) {
            val results = remember(rows, needle, sortMode) {
                listEntries(
                    rows.filter { searching && (it.searchText.contains(needle) || (digits.length >= 3 && it.searchText.contains(digits))) },
                    sortMode,
                )
            }
            TabPage(hidden = false, first = false, last = false, modifier = Modifier.weight(1f)) { list(results, null) }
        } else {
            HorizontalPager(
                state = pager,
                key = { books[it].id },
                // The neighbours are ready before the finger moves, composing them during the swipe would drop frames.
                beyondViewportPageCount = 1,
                // Paging would drop the selection.
                userScrollEnabled = selection.isEmpty(),
                modifier = Modifier.weight(1f),
            ) { page ->
                val pageBook = books[page]
                val entries = remember(rows, pageBook.id, sortMode) { listEntries(rows.filter { it.bookId == pageBook.id }, sortMode, favoritesFirst = true) }
                TabPage(hidden = !pageBook.visibleToOtherApps, first = page == 0, last = page == books.lastIndex) { list(entries, pageBook) }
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
internal data class ListEntry(val row: ContactRow, val letter: String)

/**
 * Sorts [rows] and puts the letter beside the first row of each group. With [favoritesFirst] the favorites stand
 * on top in the same order; they have no letter, because the list shows a star in its place.
 */
internal fun listEntries(rows: List<ContactRow>, sortMode: String, favoritesFirst: Boolean = false): List<ListEntry> {
    val sorted = when (sortMode) {
        "FIRST" -> rows.sortedBy { it.sortKeyGiven }
        "ORG" -> rows.sortedWith(compareBy({ it.organization.isBlank() }, { it.organization.lowercase(Locale.ROOT) }, { it.sortKey }))
        "RECENT" -> rows.sortedByDescending { it.id }
        else -> rows
    }
    val (favorites, others) = sorted.partition { favoritesFirst && it.favorite }
    var last = ""
    return favorites.map { ListEntry(it, "") } + others.map { row ->
        val letter = letterOf(row, sortMode)
        ListEntry(row, letter.takeIf { it != last }.orEmpty()).also { last = letter }
    }
}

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

/** Ground, icon and hint follow the swipe in both worlds. The input itself exists only once and lies on top. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, split: () -> WorldSplit, modifier: Modifier = Modifier) {
    val hint = stringResource(R.string.search_hint)
    val hidden by remember(split) { derivedStateOf { split().hidden } }
    Box(modifier.height(52.dp)) {
        SplitWorld(split, Modifier.matchParentSize().clearAndSetSemantics { }) {
            val scheme = MaterialTheme.colorScheme
            Row(
                Modifier.clip(CircleShape).background(scheme.surface).padding(start = 18.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                if (value.isEmpty()) {
                    Text(hint, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        World(hidden) {
            val scheme = MaterialTheme.colorScheme
            Row(Modifier.matchParentSize().padding(start = 50.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                    cursorBrush = SolidColor(scheme.primary),
                    modifier = Modifier.weight(1f).semantics { contentDescription = hint },
                )
                if (value.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.search_clear), tint = scheme.onSurfaceVariant)
                    }
                }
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
            .combinedClickable(onLongClickLabel = stringResource(R.string.select), onClick = onClick, onLongClick = onLongClick)
            .semantics { this.selected = selected }
            .heightIn(min = 60.dp)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (letter != null && row.favorite) {
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Star, contentDescription = stringResource(R.string.favorite), tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        } else if (letter != null) {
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
