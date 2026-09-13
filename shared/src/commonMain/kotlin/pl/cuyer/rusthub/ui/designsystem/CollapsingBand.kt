package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Scroll state of the identity band that sits between a collapsing top app bar
 * and a tab row: [heightOffset] runs from 0 (fully shown) down to
 * [heightOffsetLimit] (scrolled away entirely), the band's own measured height.
 *
 * The band used to shrink with the bar's collapse fraction instead. The bar
 * collapses across ~50dp of finger travel and the band is two to three times
 * that tall, so it moved at two to three times the finger's speed and read as
 * a zip. As a nested-scroll participant of its own it moves 1:1 with the
 * content: the bar collapses first (it is the outer connection and takes the
 * pre-scroll), then the band scrolls away under it over its own height, and
 * on the way back the band returns before the bar. On release it springs to
 * the nearer edge on [appEdgeSettleSpec] - spatial speed without the bounce,
 * because a bounce against the clamp draws as the band trembling at its edge -
 * so nothing rests half-clipped.
 */
@Stable
class CollapsingBandState(initialHeightOffset: Float = 0f) {
    /** 0 when fully shown, [heightOffsetLimit] when scrolled away. */
    var heightOffset: Float by mutableFloatStateOf(initialHeightOffset)
        internal set

    /** Minus the band's measured height; 0 until the band has been laid out. */
    var heightOffsetLimit: Float by mutableFloatStateOf(0f)
        internal set

    val collapsedFraction: Float
        get() = if (heightOffsetLimit == 0f) {
            0f
        } else {
            (heightOffset / heightOffsetLimit).coerceIn(0f, 1f)
        }

    internal fun updateLimit(newLimit: Float) {
        val wasHidden = heightOffsetLimit != 0f && heightOffset <= heightOffsetLimit
        heightOffsetLimit = newLimit
        heightOffset = if (wasHidden) newLimit else heightOffset.coerceIn(newLimit, 0f)
    }

    /** Moves by [delta] within the range and returns what was actually used. */
    internal fun consume(delta: Float): Float {
        val previous = heightOffset
        heightOffset = (previous + delta).coerceIn(heightOffsetLimit, 0f)
        return heightOffset - previous
    }

    companion object {
        val Saver: Saver<CollapsingBandState, Float> = Saver(
            save = { it.heightOffset },
            restore = { CollapsingBandState(initialHeightOffset = it) },
        )
    }
}

@Composable
fun rememberCollapsingBandState(): CollapsingBandState =
    rememberSaveable(saver = CollapsingBandState.Saver) { CollapsingBandState() }

/**
 * The connection that drives [state]. Place it INSIDE the top app bar's own
 * `nestedScroll` (on the Scaffold content), so pre-scroll reaches the bar
 * first and post-scroll reaches the band first.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberCollapsingBandConnection(state: CollapsingBandState): NestedScrollConnection {
    val settleSpec = appEdgeSettleSpec()
    return remember(state, settleSpec) { CollapsingBandNestedScrollConnection(state, settleSpec) }
}

private class CollapsingBandNestedScrollConnection(
    private val state: CollapsingBandState,
    private val settleSpec: AnimationSpec<Float>,
) : NestedScrollConnection {

    // The settle in flight. A post-fling runs outside the scrollable's own
    // mutex, so nothing else stops it when the next finger lands; left alone it
    // keeps writing its trajectory over every delta the finger consumes, and the
    // band judders between the two. Any scroll delta at all means the content
    // is moving again, so it ends the settle first.
    private var settle: Job? = null

    private fun interrupt(delta: Float) {
        if (delta != 0f) settle?.cancel()
    }

    // Content moving up: hide the band with whatever the bar left over, before
    // the list gets to scroll.
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        interrupt(available.y)
        if (available.y >= 0f) return Offset.Zero
        val c = state.consume(available.y)
        return Offset(0f, c)
    }

    // Content moving down and the list is already at its top: bring the band
    // back before the bar (the outer connection) re-expands.
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        interrupt(available.y)
        if (available.y <= 0f) return Offset.Zero
        val c = state.consume(available.y)
        return Offset(0f, c)
    }

    // A band left part-way is a band with its text cut in half, so it springs
    // to the nearer edge the way the bar settles itself. Unless the band is
    // fully shown, the fling's velocity ends here: handed on, the bar would
    // decay-expand on the same fling the band is using to hide.
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        val limit = state.heightOffsetLimit
        val offset = state.heightOffset
        if (limit == 0f || offset == 0f) return Velocity.Zero
        if (offset != limit) {
            val target = if (state.collapsedFraction < 0.5f) 0f else limit
            settle?.cancel()
            coroutineScope {
                val job = launch {
                    AnimationState(initialValue = offset).animateTo(target, settleSpec) {
                        // The settle spring does not overshoot, but the state stays within
                        // the band's range regardless, so a frame past the edge can never
                        // read as a dip.
                        state.heightOffset = value.coerceIn(limit, 0f)
                    }
                }
                settle = job
                job.join()
                if (settle === job) settle = null
            }
        }
        return available
    }
}

/**
 * Lays the band out at its scrolled height: the part pushed above the top is
 * clipped away rather than drawn over the app bar, and the whole band fades as
 * it goes. Offset and fraction are read in the layout and draw phases only, so
 * a scroll frame never recomposes the header.
 */
fun Modifier.collapsingBand(state: CollapsingBandState): Modifier = this
    .clipToBounds()
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val visibleHeight = (placeable.height + state.heightOffset)
            .roundToInt()
            .coerceIn(0, placeable.height)
        layout(placeable.width, visibleHeight) {
            placeable.place(0, visibleHeight - placeable.height)
        }
    }
    .onSizeChanged { size ->
        val limit = -size.height.toFloat()
        if (state.heightOffsetLimit != limit) state.updateLimit(limit)
    }
    .graphicsLayer { alpha = 1f - state.collapsedFraction }
