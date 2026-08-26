package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.launch

/**
 * Loading shimmer used by every placeholder row and [AppAsyncImage] loading slot in the app.
 *
 * Implemented as a [Modifier.Node] rather than `composed { }`: the node keeps the animation
 * loop and per-frame invalidation entirely in the Draw phase, so applying `.shimmer()` adds
 * nothing to composition — no extra recomposition scope per use site, which matters when a
 * loading list shows dozens of shimmer boxes at once. Theme values are resolved here, at the
 * call site, because a modifier node cannot read Material's composition locals.
 */
@Composable
fun Modifier.shimmer(): Modifier = this
    .clip(MaterialTheme.shapes.extraSmall)
    .then(ShimmerElement(MaterialTheme.colorScheme.surfaceContainerHighest))
    .clearAndSetSemantics {}

private data class ShimmerElement(
    val color: Color,
) : ModifierNodeElement<ShimmerNode>() {
    override fun create(): ShimmerNode = ShimmerNode(color)

    override fun update(node: ShimmerNode) {
        node.color = color
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shimmer"
        properties["color"] = color
    }
}

private class ShimmerNode(
    var color: Color,
) : Modifier.Node(), DrawModifierNode {

    /** Diagonal offset of the gradient sweep; written by the frame loop, read only in [draw]. */
    private var translate = 0f

    override fun onAttach() {
        // Same pattern as foundation's basicMarquee node: the frame loop lives in the node's
        // coroutineScope (cancelled automatically on detach) and each frame only invalidates
        // draw, never composition. Phase is derived from absolute frame time, so every shimmer
        // on screen sweeps in unison instead of restarting per attach.
        coroutineScope.launch {
            while (true) {
                withInfiniteAnimationFrameNanos { frameTimeNanos ->
                    val elapsedMs = (frameTimeNanos / NANOS_PER_MILLI) % DURATION_MS
                    translate = elapsedMs.toFloat() / DURATION_MS * TARGET_TRANSLATE
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val brush = Brush.linearGradient(
            colors = listOf(
                color.copy(alpha = 0.5f),
                color.copy(alpha = 0.7f),
                color.copy(alpha = 0.5f),
            ),
            start = Offset.Zero,
            end = Offset(x = translate, y = translate),
        )
        drawRect(brush)
        drawContent()
    }

    private companion object {
        const val DURATION_MS = 1000L
        const val TARGET_TRANSLATE = 1000f
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
