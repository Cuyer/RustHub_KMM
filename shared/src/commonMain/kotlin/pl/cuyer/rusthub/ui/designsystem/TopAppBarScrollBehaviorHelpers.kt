package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * The app's exit-until-collapsed behaviour for a details screen's flexible top bar. Two
 * things differ from [TopAppBarDefaults.exitUntilCollapsedScrollBehavior], and both are what
 * the reader sees every time a list under the bar is scrolled:
 *
 * 1. **It consumes exactly what it moved.** Material's connection answers the frame in which
 *    the bar finishes collapsing by claiming the whole delta: a 30 px scroll with 5 px of bar
 *    left moves the bar 5 px and reports 30 consumed, so the list under it loses 25 px. During
 *    a drag that is a one-frame lag; during a fling it is a hitch exactly where the bar comes to
 *    rest, and on iOS, where a flick moves 60 px a frame, a visible hop. Here the list is
 *    handed every pixel the bar did not take, so the collapse and the scroll are one motion.
 * 2. **It settles at spatial speed, critically damped.** M3 settles a half-scrolled bar with
 *    `MotionSchemeKeyTokens.DefaultEffects`, which under `MotionScheme.expressive()` is
 *    damping 1.0 / stiffness 1600 - a spring drawn for alpha and colour. Across the ~100dp a
 *    medium flexible bar travels that is a pop, not a movement. The spatial spring has the
 *    right duration but it bounces, and `TopAppBarState.heightOffset` is clamped: the
 *    overshoot is cut off while every swing back inside the range still shows, as a bar that
 *    peeks open at its edge a few times before it rests. [appEdgeSettleSpec] keeps the
 *    spatial stiffness and drops the bounce; the identity band settles on the same spring.
 *
 * Use this everywhere instead of calling [TopAppBarDefaults] directly.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun appExitUntilCollapsedScrollBehavior(
    state: TopAppBarState = rememberTopAppBarState(),
): TopAppBarScrollBehavior {
    // Singletons per motion scheme and density, so the remember below still hits on every
    // recomposition and the bar keeps skipping.
    val snapAnimationSpec = appEdgeSettleSpec()
    val flingAnimationSpec = rememberSplineBasedDecay<Float>()
    return remember(state, snapAnimationSpec, flingAnimationSpec) {
        AppExitUntilCollapsedScrollBehavior(state, snapAnimationSpec, flingAnimationSpec)
    }
}

/**
 * The spring for settling a value that is clamped at its edges - a bar's height offset, the
 * identity band's. It takes the spatial spec's stiffness, so the movement lasts as long as
 * everything else that moves, at critical damping: the spatial spring's bounce is drawn for
 * free movement, and against a clamp the overshoot is clipped while each swing back inside
 * the range still draws, which reads as the band trembling at its edge after a small drag.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun appEdgeSettleSpec(): AnimationSpec<Float> {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    return remember(spatial) {
        val stiffness = (spatial as? SpringSpec<Float>)?.stiffness ?: Spring.StiffnessMediumLow
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private class AppExitUntilCollapsedScrollBehavior(
    override val state: TopAppBarState,
    override val snapAnimationSpec: AnimationSpec<Float>,
    override val flingAnimationSpec: DecayAnimationSpec<Float>,
) : TopAppBarScrollBehavior {

    override val isPinned: Boolean = false

    // The settle in flight; see the identity band's connection for why a scroll delta ends it.
    private var settleJob: Job? = null

    private fun interrupt(delta: Float) {
        if (delta != 0f) settleJob?.cancel()
    }

    override val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        // Content moving up: the bar collapses first, but only claims the pixels it used.
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            interrupt(available.y)
            if (available.y > 0f) return Offset.Zero
            val previous = state.heightOffset
            state.heightOffset = previous + available.y
            return Offset(0f, state.heightOffset - previous)
        }

        // Content moving down and the list already at its top: the bar re-expands with what
        // is left. `TopAppBarState.heightOffset` clamps itself, so both branches report the
        // real movement.
        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            interrupt(consumed.y + available.y)
            state.contentOffset += consumed.y
            // Keyed on the content's own movement, not on the sign of what is left: with the
            // band consuming ahead of the bar, `available` is often a float residue of minus a
            // few millionths while `consumed` is the band's positive movement, and Material's
            // `available < 0 || consumed < 0` would add that movement to the bar and creep it
            // open by exactly the amount the band came out.
            if (consumed.y < 0f) {
                val previous = state.heightOffset
                state.heightOffset = previous + consumed.y
                return Offset(0f, state.heightOffset - previous)
            }
            if (available.y > ScrollEpsilon) {
                val previous = state.heightOffset
                state.heightOffset = previous + available.y
                return Offset(0f, state.heightOffset - previous)
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (available.y > 0f) {
                // Scrolled all the way down: reset the running content offset so float error
                // cannot accumulate across sessions of scrolling.
                state.contentOffset = 0f
            }
            return settle(available.y)
        }
    }

    /**
     * Carries a fling's leftover velocity into the bar, then springs a bar left part-way to
     * the nearer edge, the way Material does - a bar that rests half-collapsed is a bar with
     * its title cut in half.
     */
    private suspend fun settle(velocity: Float): Velocity {
        // Within half a pixel of an edge counts as resting on it: a flexible bar re-measures
        // its limit every frame and the value drifts by up to a pixel, so an exact comparison
        // sees a "part-way" bar where the eye sees a collapsed one, and settles it open.
        val atExpanded = state.heightOffset >= -EdgeTolerance
        val atCollapsed = state.heightOffset <= state.heightOffsetLimit + EdgeTolerance
        if (atExpanded || atCollapsed) return Velocity.Zero
        var remainingVelocity = velocity
        settleJob?.cancel()
        coroutineScope {
            val job = launch {
                if (abs(velocity) > 1f) {
                    var lastValue = 0f
                    AnimationState(initialValue = 0f, initialVelocity = velocity).animateDecay(
                        flingAnimationSpec,
                    ) {
                        val delta = value - lastValue
                        val initialHeightOffset = state.heightOffset
                        state.heightOffset = initialHeightOffset + delta
                        val consumed = abs(initialHeightOffset - state.heightOffset)
                        lastValue = value
                        remainingVelocity = this.velocity
                        // Stop the moment the bar reaches an edge and cannot use the movement.
                        if (abs(delta - consumed) > 0.5f) this.cancelAnimation()
                    }
                }
                if (state.heightOffset < -EdgeTolerance &&
                    state.heightOffset > state.heightOffsetLimit + EdgeTolerance
                ) {
                    AnimationState(initialValue = state.heightOffset).animateTo(
                        targetValue = if (state.collapsedFraction < 0.5f) {
                            0f
                        } else {
                            state.heightOffsetLimit
                        },
                        animationSpec = snapAnimationSpec,
                    ) {
                        state.heightOffset = value
                    }
                }
            }
            settleJob = job
            job.join()
            if (settleJob === job) settleJob = null
        }
        return Velocity(0f, remainingVelocity)
    }
}

/** Distance from an edge, in px, within which the bar counts as resting on it. */
private const val EdgeTolerance = 0.5f

/** Below this a post-scroll leftover is float residue, not movement. */
private const val ScrollEpsilon = 0.001f
