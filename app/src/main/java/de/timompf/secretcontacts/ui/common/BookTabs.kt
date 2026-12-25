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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import de.timompf.secretcontacts.data.db.BookEntity
import de.timompf.secretcontacts.ui.theme.World
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor

private val Corner = 22.dp
private val Gap = 6.dp
private val Edge = 8.dp
private val MinTabWidth = 156.dp
private val TabHeight = 72.dp

/** Space above and below a tab that is not selected. */
private val SpaceAbove = 4.dp
private val SpaceBelow = 8.dp

/** Size of the curve that leads from the selected tab into the page. */
private val Curve = 14.dp

/** Up to this part of the way the tab still stands on the page and only its curves shrink. Then it lifts off. */
private const val LiftOff = 0.2f

/** Visible books first, so that light always sits on the left. */
fun tabOrder(books: List<BookEntity>): List<BookEntity> = books.sortedBy { !it.visibleToOtherApps }

/**
 * The books as tabs of a card index. The selected tab is a little taller and grows into the page below it, the
 * others lie above the page as cards of their own. Two books share the width, more of them scroll sideways.
 *
 * [position] is the place between the books while the user swipes, 0.5 is halfway from the first to the second.
 * The tabs grow, come loose and scroll along with it. It is only read while drawing, so that a swipe does not recompose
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
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val inner = maxWidth - Edge * 2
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
            Modifier.horizontalScroll(scroll).selectableGroup().padding(horizontal = Edge),
            horizontalArrangement = Arrangement.spacedBy(Gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            books.forEachIndexed { index, book ->
                val selected = book.id == selectedId()
                // 0 is selected, 1 is a card of its own.
                val loose: () -> Float = { abs(place() - index).coerceAtMost(1f) }
                World(hidden = !book.visibleToOtherApps) {
                    val ground = MaterialTheme.colorScheme.background
                    Surface(
                        modifier = Modifier
                            .width(width)
                            .drawBehind { drawCurves(ground, 1f - loose() / LiftOff, first = index == 0, last = index == books.lastIndex) }
                            .graphicsLayer {
                                shape = TabForm(loose())
                                clip = true
                            }
                            .selectable(selected, role = Role.Tab) { onSelect(book) },
                        color = ground,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ) {
                        Row(
                            // Keeps the content in the middle of the visible part.
                            Modifier.heightIn(min = TabHeight).graphicsLayer { translationY = (SpaceAbove - SpaceBelow).toPx() / 2 * loose() }.padding(horizontal = 16.dp, vertical = 8.dp),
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

/** Outline of a tab: at 0 [loose] it stands on the page, at 1 it is a card with space around it. */
private data class TabForm(val loose: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val top = CornerRadius(Corner.toPx())
        val lifted = ((loose - LiftOff) / (1f - LiftOff)).coerceAtLeast(0f)
        val bottom = CornerRadius(Corner.toPx() * lifted)
        val area = Rect(0f, SpaceAbove.toPx() * loose, size.width, size.height - SpaceBelow.toPx() * lifted)
        Outline.Rounded(RoundRect(area, top, top, bottom, bottom))
    }
}

/** The curves on both sides of the selected tab. [grown] is 1 when the tab is selected. */
private fun DrawScope.drawCurves(color: Color, grown: Float, first: Boolean, last: Boolean) {
    if (grown <= 0f) return
    val ltr = layoutDirection == LayoutDirection.Ltr
    // At the edge of the screen there is less room.
    fun radius(outer: Boolean) = (if (outer) Edge else Curve).toPx() * grown
    val left = radius(if (ltr) first else last)
    val right = radius(if (ltr) last else first)
    val bottom = size.height
    val path = Path().apply {
        moveTo(0f, bottom - left)
        arcTo(Rect(-2 * left, bottom - 2 * left, 0f, bottom), 0f, 90f, false)
        lineTo(0f, bottom)
        close()
        moveTo(size.width, bottom - right)
        arcTo(Rect(size.width, bottom - 2 * right, size.width + 2 * right, bottom), 180f, -90f, false)
        lineTo(size.width, bottom)
        close()
    }
    drawPath(path, color)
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
