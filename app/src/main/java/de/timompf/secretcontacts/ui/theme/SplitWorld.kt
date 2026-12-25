package de.timompf.secretcontacts.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.floor

/**
 * The worlds on screen during a swipe. The screen belongs to the world [startHidden] up to [edge], a share of its
 * width, and to [endHidden] behind it.
 */
data class WorldSplit(val startHidden: Boolean, val endHidden: Boolean, val edge: Float) {
    /** The world that fills the bigger part of the screen. */
    val hidden: Boolean get() = if (edge >= 0.5f) startHidden else endHidden

    companion object {
        fun whole(hidden: Boolean) = WorldSplit(hidden, hidden, 1f)

        /** The split at [position] between pages lying side by side, 0.5 is halfway from the first to the second. */
        fun at(position: Float, pages: Int, hidden: (Int) -> Boolean): WorldSplit {
            if (pages == 0) return whole(false)
            val place = position.coerceIn(0f, pages - 1f)
            val page = floor(place).toInt()
            val share = place - page
            val start = hidden(page)
            val end = if (share == 0f) start else hidden(page + 1)
            return if (start == end) whole(start) else WorldSplit(start, end, 1f - share)
        }
    }
}

/** Tells the navigation bar which worlds the contact list shows. */
class ListWorld(hidden: Boolean) {
    /** Reads the current split. A function, so that a swipe only redraws the bar. */
    var split: () -> WorldSplit by mutableStateOf({ WorldSplit.whole(hidden) })

    companion object {
        val Saver = Saver<ListWorld, Boolean>(save = { it.split().hidden }, restore = { ListWorld(it) })
    }
}

/**
 * Shows [content] in the worlds of [split], cut along the edge of the page that is being swiped. While two worlds
 * are on screen the content exists twice, so it must not hold state of its own.
 */
@Composable
fun SplitWorld(split: () -> WorldSplit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val worlds by remember(split) { derivedStateOf { split().let { listOf(it.startHidden, it.endHidden).distinct() } } }
    val main by remember(split) { derivedStateOf { split().hidden } }
    var left by remember { mutableFloatStateOf(0f) }
    var screen by remember { mutableFloatStateOf(0f) }
    Box(
        modifier.onPlaced {
            left = it.positionInRoot().x
            screen = it.findRootCoordinates().size.width.toFloat()
        },
        propagateMinConstraints = true,
    ) {
        for (hidden in worlds) {
            key(hidden) {
                Box(
                    Modifier
                        .graphicsLayer {
                            val now = split()
                            clip = now.startHidden != now.endHidden
                            if (clip) shape = Side(start = hidden == now.startHidden, edge = now.edge * screen, left = left, screen = screen)
                        }
                        .then(if (hidden == main) Modifier else Modifier.clearAndSetSemantics { }),
                    propagateMinConstraints = true,
                ) { World(hidden, content) }
            }
        }
    }
}

/** The part of an element on one side of the [edge]. The element begins at [left], both count from the left of the [screen]. */
private data class Side(val start: Boolean, val edge: Float, val left: Float, val screen: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        val cut = ((if (ltr) edge else screen - edge) - left).coerceIn(0f, size.width)
        return Outline.Rectangle(if (start == ltr) Rect(0f, 0f, cut, size.height) else Rect(cut, 0f, size.width, size.height))
    }
}
