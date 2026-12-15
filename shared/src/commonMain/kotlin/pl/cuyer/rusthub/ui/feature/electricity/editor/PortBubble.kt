package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
 * A port's name over the board, like a plain tooltip, with its [role] ("Trigger", "Status
 * signal") on a second line when it has one: placed above [anchor] (the port's
 * screen position in dp) and kept inside the board. [anchor] is read while placing, so
 * panning moves the bubble without recomposing. Visual only: screen readers name ports
 * through the board's semantics layer. It takes no pointer input (no Surface, which would
 * swallow touches), so a tap on a port under the bubble still reaches the board.
 */
@Composable
internal fun PortBubble(
    name: String,
    role: String?,
    anchor: () -> Offset,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.inverseOnSurface
    Column(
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
    ) {
        Text(text = name, style = MaterialTheme.typography.labelLarge, color = color)
        if (role != null) {
            Text(
                text = role,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = ROLE_ALPHA),
            )
        }
    }
}

private const val ROLE_ALPHA = 0.8f

private val BUBBLE_GAP = 32.dp
