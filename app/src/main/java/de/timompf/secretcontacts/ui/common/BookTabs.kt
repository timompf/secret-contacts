package de.timompf.secretcontacts.ui.common

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.ui.theme.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor

private val TabShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
private val Gap = 6.dp
private val MinTabWidth = 156.dp
private val TabHeight = 72.dp

/** How far a tab that is not selected sits lower than the selected one. */
private val Sink = 8.dp

/** Visible books first, so that light always sits on the left. */
fun tabOrder(books: List<BookEntity>): List<BookEntity> = books.sortedBy { !it.visibleToOtherApps }

/**
 * The books as tabs of a card index. The selected tab is a little taller and has the color of the page
 * below it. Two books share the width, more of them scroll sideways.
 *
 * [position] is the place between the books while the user swipes, 0.5 is halfway from the first to the second.
 * The tabs rise, sink and scroll along with it. It is only read while drawing, so that a swipe does not recompose
 * the tabs. Without it they move by themselves when [selectedId] changes.
 */
@Composable
fun BookTabs(
    books: List<BookEntity>,
    selectedId: () -> Long,
    subtitle: @Composable (BookEntity) -> String,
    onSelect: (BookEntity) -> Unit,
    position: (() -> Float)? = null,
) {
    if (books.isEmpty()) return
    val place by rememberUpdatedState(position ?: animatedPosition(books.indexOfFirst { it.id == selectedId() }.coerceAtLeast(0)))
    // The lower part of a tab that sits deeper is cut off, as if it stood behind the page.
    BoxWithConstraints(Modifier.fillMaxWidth().clipToBounds()) {
        val inner = maxWidth - 16.dp
        val width = maxOf((inner - Gap * (books.size - 1)) / books.size, MinTabWidth)
        val scroll = rememberScrollState()
        val density = LocalDensity.current
        // The tab of the open book moves to the middle at the speed of the swipe.
        LaunchedEffect(books, inner, density) {
            val step = with(density) { (width + Gap).toPx() }
            val margin = with(density) { ((inner - width) / 2).toPx() }
            val end = with(density) { ((width + Gap) * books.size - Gap - inner).toPx() }.coerceAtLeast(0f)
            fun middle(index: Float) = (step * index - margin).coerceIn(0f, end)
            // Straight from one book to the next, so that the tabs also start evenly at the ends of the row.
            fun target(at: Float) = lerp(middle(floor(at)), middle(ceil(at)), at - floor(at))
            var last = place()
            scroll.dispatchRawDelta(target(last) - scroll.value)
            snapshotFlow { place() }.collect { now ->
                // When the user has pushed the tabs aside before, the difference fades out instead of jumping.
                val aside = (scroll.value - target(last)) * exp(-5f * abs(now - last))
                scroll.dispatchRawDelta(target(now) + aside - scroll.value)
                last = now
            }
        }
        Row(
            Modifier.horizontalScroll(scroll).selectableGroup().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            books.forEachIndexed { index, book ->
                val selected = book.id == selectedId()
                val sink: () -> Float = { abs(place() - index).coerceAtMost(1f) }
                World(hidden = !book.visibleToOtherApps) {
                    Surface(
                        modifier = Modifier.width(width).graphicsLayer { translationY = Sink.toPx() * sink() }.clip(TabShape).selectable(selected, role = Role.Tab) { onSelect(book) },
                        shape = TabShape,
                        color = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Row(
                            // Half the way back keeps the content in the middle of the visible part.
                            Modifier.heightIn(min = TabHeight).graphicsLayer { translationY = -Sink.toPx() / 2 * sink() }.padding(horizontal = 16.dp, vertical = 8.dp),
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

@Composable
private fun animatedPosition(index: Int): () -> Float {
    val at = animateFloatAsState(index.toFloat(), label = "tab")
    return { at.value }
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
