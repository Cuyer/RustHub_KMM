package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable

/**
 * [TopAppBarDefaults.exitUntilCollapsedScrollBehavior] with the app's own settle
 * animation instead of Material's.
 *
 * M3 settles a half-scrolled bar with `MotionSchemeKeyTokens.DefaultEffects`,
 * which under `MotionScheme.expressive()` is damping 1.0 / stiffness 1600 — a
 * spring drawn for alpha and colour. Across the ~100dp a medium flexible bar
 * travels that is a pop, not a movement, and it is what the reader sees every
 * time they scroll a list back to the top. Everything else in this app that
 * MOVES is on a spatial spec (damping 0.8 / stiffness 380): `AppExpandable`'s
 * expandVertically, [AppSearchTopBar]'s reveal, `ListScreenTransitions`. The
 * largest moving surface on a details screen was the last one still snapping.
 *
 * Use this everywhere instead of calling [TopAppBarDefaults] directly.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun appExitUntilCollapsedScrollBehavior(
    state: TopAppBarState = rememberTopAppBarState(),
): TopAppBarScrollBehavior =
    TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        state = state,
        // A singleton per motion scheme, so the behavior's own
        // remember(state, canScroll, snapAnimationSpec, flingAnimationSpec)
        // still hits on every recomposition.
        snapAnimationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
    )

/**
 * Runs a collapsed bar back open under animation, for the cases where the SCREEN
 * decides the bar belongs open rather than the reader's finger — item details
 * resets it whenever the pager settles on a different tab.
 *
 * Assigning `heightOffset = 0f` is what this replaces: it moved the bar and the
 * band under it a hundred pixels in a single frame, which reads as the page
 * jumping rather than the bar returning. The sibling of
 * [androidx.compose.material3.SearchBarScrollBehavior]'s `animateReveal`, and it
 * clears `contentOffset` for the same reason that one does — the bar's scrolled
 * container colour is keyed off it.
 */
@OptIn(ExperimentalMaterial3Api::class)
suspend fun TopAppBarState.animateExpand(animationSpec: AnimationSpec<Float>) {
    contentOffset = 0f
    if (heightOffset == 0f) return

    AnimationState(initialValue = heightOffset).animateTo(
        targetValue = 0f,
        animationSpec = animationSpec,
    ) {
        heightOffset = value
    }
    heightOffset = 0f
    contentOffset = 0f
}
