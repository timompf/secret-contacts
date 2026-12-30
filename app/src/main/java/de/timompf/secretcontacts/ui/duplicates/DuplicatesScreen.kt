package de.timompf.secretcontacts.ui.duplicates

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.timompf.secretcontacts.App
import de.timompf.secretcontacts.R
import de.timompf.secretcontacts.core.duplicates.DuplicateGroup
import de.timompf.secretcontacts.core.duplicates.DuplicateReason
import de.timompf.secretcontacts.core.model.Visibility
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.data.db.ContactRow
import de.timompf.secretcontacts.ui.common.Avatar
import de.timompf.secretcontacts.ui.common.EmptyState
import de.timompf.secretcontacts.ui.common.FixedSlotText
import de.timompf.secretcontacts.ui.common.VisibilityLabel
import de.timompf.secretcontacts.ui.common.WorldCard
import de.timompf.secretcontacts.ui.theme.SystemBarIcons

/** Contacts shown per group in the overview. The comparison shows all of them. */
private const val ROWS_PER_GROUP = 4

/** All contacts that may exist more than once. Every contact lies in its world, so mixed groups are seen at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesScreen(app: App, rows: List<ContactRow>, books: List<BookEntity>, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    // Null until the first comparison is done.
    val groups by app.repository.duplicates.collectAsStateWithLifecycle(initialValue = null)
    val hasDismissed by app.repository.hasDismissedDuplicates.collectAsStateWithLifecycle(initialValue = false)
    val rowById = remember(rows) { rows.associateBy { it.id } }
    val bookById = remember(books) { books.associateBy { it.id } }
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { FixedSlotText { Text(stringResource(R.string.duplicates_title), modifier = Modifier.semantics { heading() }) } },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = scheme.background, scrolledContainerColor = scheme.background),
            )
        },
    ) { padding ->
        SystemBarIcons(top = scheme.background, bottom = scheme.background)
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 24.dp + bottom),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val loaded = groups
            if (loaded.isNullOrEmpty()) {
                item {
                    EmptyState(
                        if (loaded == null) Icons.Outlined.ContentCopy else Icons.Outlined.CheckCircle,
                        stringResource(if (loaded == null) R.string.duplicates_searching else R.string.duplicates_empty),
                        Modifier.padding(top = 48.dp),
                    )
                }
            } else {
                val (certain, maybe) = loaded.partition { it.certain }
                section(R.string.duplicates_certain, null, certain, rowById, bookById, onOpen)
                section(R.string.duplicates_maybe, R.string.duplicates_maybe_hint, maybe, rowById, bookById, onOpen)
            }
            if (hasDismissed && loaded != null) {
                item {
                    TextButton(onClick = app.repository::restoreDismissedDuplicates, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.duplicates_restore))
                    }
                }
            }
        }
    }
}

private fun LazyListScope.section(
    title: Int,
    hint: Int?,
    groups: List<DuplicateGroup>,
    rows: Map<Long, ContactRow>,
    books: Map<Long, BookEntity>,
    onOpen: (Long) -> Unit,
) {
    if (groups.isEmpty()) return
    item(key = title) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            if (hint != null) {
                Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
    items(groups, key = { "g${it.ids.first()}" }) { group ->
        // The list of contacts may be a moment ahead of the comparison.
        val members = group.ids.mapNotNull(rows::get)
        if (members.size > 1) GroupCard(group, members, books) { onOpen(members.first().id) }
    }
}

@Composable
private fun GroupCard(group: DuplicateGroup, members: List<ContactRow>, books: Map<Long, BookEntity>, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).clickable(onClickLabel = stringResource(R.string.duplicates_compare), onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val shown = if (members.size > ROWS_PER_GROUP) members.take(ROWS_PER_GROUP - 1) else members
        for (row in shown) {
            val book = books[row.bookId]
            val hidden = !Visibility.effective(row.visibility, book?.visibleToOtherApps == true)
            WorldCard(hidden, shape = RectangleShape) {
                Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.outlineVariant).padding(1.dp)) { Avatar(row.displayName) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(row.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (row.organization.isNotBlank() && row.organization != row.displayName) {
                            Text(row.organization, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        VisibilityLabel(hidden, prefix = book?.name)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(scheme.surface).heightIn(min = 48.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                val more = members.size - shown.size
                if (more > 0) Text(pluralStringResource(R.plurals.duplicates_more, more, more), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                Text(reasonText(group.reasons), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun reasonText(reasons: Set<DuplicateReason>): String {
    val name = DuplicateReason.NAME in reasons
    val number = DuplicateReason.NUMBER in reasons
    val email = DuplicateReason.EMAIL in reasons
    return stringResource(
        when {
            name && number && email -> R.string.reason_all
            name && number -> R.string.reason_name_number
            name && email -> R.string.reason_name_email
            number && email -> R.string.reason_number_email
            number -> R.string.reason_number
            email -> R.string.reason_email
            else -> R.string.reason_name
        },
    )
}
