package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * A port's name over the board, like a plain tooltip: placed above [anchor] (the port's
 * screen position in dp) and kept inside the board. [anchor] is read while placing, so
 * panning moves the bubble without recomposing. Visual only: screen readers name ports
 * through the board's semantics layer. It takes no pointer input (no Surface, which would
 * swallow touches), so a tap on a port under the bubble still reaches the board.
 */
@Composable
internal fun PortBubble(
    name: String,
    anchor: () -> Offset,
    modifier: Modifier = Modifier,
) {
    Text(
        text = name,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = modifier
            .clearAndSetSemantics { }
            .layout { measurable, constraints ->
                val bubble = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                layout(width, height) {
                    val port = anchor() * density
                    val gap = BUBBLE_GAP.roundToPx()
                    val x = (port.x - bubble.width / 2f).roundToInt()
                        .coerceIn(0, (width - bubble.width).coerceAtLeast(0))
                    // Above the port, out from under the finger; below it near the top edge.
                    val above = (port.y - bubble.height - gap).roundToInt()
                    val y = if (above >= 0) above else (port.y + gap).roundToInt()
                    bubble.place(x, y.coerceIn(0, (height - bubble.height).coerceAtLeast(0)))
                }
            }
            .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

private val BUBBLE_GAP = 32.dp
