package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import kotlin.math.roundToInt

/**
 * Slides a band up under whatever sits above it as [collapsedFraction] runs
 * 0 -> 1, giving back its own height as it goes.
 *
 * Meant for the identity band between a collapsing top app bar and a tab row:
 * fed the bar's own `collapsedFraction`, the band scrolls away on the same
 * gesture as the bar while the tab row stays pinned directly under it.
 *
 * The fraction is read inside the `layout` and `graphicsLayer` lambdas, so a
 * scroll frame invalidates measurement and drawing of this node alone - never
 * composition. `clipToBounds` is the outermost link on purpose: it takes its
 * size from the shrunken node below it, so the part of the band that has been
 * pushed above it is cut off instead of drawing over the app bar.
 */
fun Modifier.collapsingBand(collapsedFraction: () -> Float): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val visibleHeight =
            (placeable.height * (1f - collapsedFraction().coerceIn(0f, 1f))).roundToInt()
        layout(placeable.width, visibleHeight) {
            placeable.place(0, visibleHeight - placeable.height)
        }
    }
    .graphicsLayer { alpha = 1f - collapsedFraction().coerceIn(0f, 1f) }
