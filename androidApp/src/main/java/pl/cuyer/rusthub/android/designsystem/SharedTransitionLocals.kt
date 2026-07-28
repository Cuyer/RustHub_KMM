package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.ui.LocalNavAnimatedContentScope

/**
 * Root [SharedTransitionScope] provided by NavigationRoot's
 * SharedTransitionLayout. Null in previews and hosts that don't wrap content
 * in a shared transition layout.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Shares this element's bounds with the element carrying the same [key] on
 * the other side of a navigation transition. No-op when no
 * [SharedTransitionScope] is available or when [enabled] is false — pass
 * false in two-pane layouts where both ends are visible at the same time.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.navSharedBounds(key: String, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    val sharedTransitionScope = LocalSharedTransitionScope.current ?: return this
    return with(sharedTransitionScope) {
        sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = LocalNavAnimatedContentScope.current,
        )
    }
}
