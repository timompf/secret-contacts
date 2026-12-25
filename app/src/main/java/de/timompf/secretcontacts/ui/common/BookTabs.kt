package de.timompf.secretcontacts.ui.common

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.ui.theme.World

private val TabShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val Gap = 6.dp
private val MinTabWidth = 156.dp

/** Visible books first, so that light always sits on the left. */
fun tabOrder(books: List<BookEntity>): List<BookEntity> = books.sortedBy { !it.visibleToOtherApps }

/**
 * The books as tabs of a card index. The selected tab is a little taller and has the color of the page
 * below it. Two books share the width, more of them scroll sideways.
 */
@Composable
fun BookTabs(books: List<BookEntity>, selectedId: Long, subtitle: @Composable (BookEntity) -> String, onSelect: (BookEntity) -> Unit) {
    if (books.isEmpty()) return
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inner = maxWidth - 16.dp
        val width = maxOf((inner - Gap * (books.size - 1)) / books.size, MinTabWidth)
        val scroll = rememberScrollState()
        val index = books.indexOfFirst { it.id == selectedId }
        val density = LocalDensity.current
        // Paging through the books can select a tab that is off screen.
        LaunchedEffect(index, width) {
            if (index >= 0) scroll.animateScrollTo(with(density) { ((width + Gap) * index - (inner - width) / 2).roundToPx() }.coerceAtLeast(0))
        }
        Row(
            Modifier.horizontalScroll(scroll).selectableGroup().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (book in books) {
                val selected = book.id == selectedId
                World(hidden = !book.visibleToOtherApps) {
                    Surface(
                        modifier = Modifier.width(width).clip(TabShape).selectable(selected, role = Role.Tab) { onSelect(book) },
                        shape = TabShape,
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Row(
                            Modifier.heightIn(min = if (selected) 72.dp else 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VisibilityIcon(!book.visibleToOtherApps, Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(book.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                FixedSlotText { Text(subtitle(book), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The page below the tabs, in the colors of the selected book. */
@Composable
fun TabPage(hidden: Boolean, first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    World(hidden) {
        Surface(
            modifier = modifier.fillMaxSize(),
            // The corner below the selected tab stays square, so that tab and page read as one piece.
            shape = RoundedCornerShape(topStart = if (first) 0.dp else 22.dp, topEnd = if (last) 0.dp else 22.dp),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
            content = content,
        )
    }
}
