package pl.cuyer.rusthub.ui.designsystem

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
 * Use this everywhere instead of calling [TopAppBarDefaults] directly. Item details
 * is the one deliberate exception: its bar keeps Material's own settle, which
 * read more naturally there than the spatial spring did.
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

