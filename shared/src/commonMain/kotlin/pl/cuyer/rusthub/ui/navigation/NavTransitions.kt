@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene

/** The transforms NavDisplay installs; predictive pop's Int (gesture pop
 *  count) is unused — same transform for one entry or three. */
class RustHubNavTransitions(
    val push: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform,
    val pop: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform,
    val predictivePop: AnimatedContentTransitionScope<Scene<NavKey>>.(Int) -> ContentTransform,
)

/**
 * One explicit navigation transform for both platforms — NavDisplay's defaults
 * differ per platform, so the same tap animated differently on iPhone than on
 * Android. Fade-through, matching scrubline: the outgoing pane drops on the
 * fast effects spring while the incoming rises on the default one, so the
 * crossing point is two low alphas over the background instead of two
 * half-images over each other (no see-through ghost). zIndex puts the pushed
 * screen above and the popped screen below.
 */
@Composable
fun rememberRustHubNavTransitions(): RustHubNavTransitions {
    val enterSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.defaultEffectsSpec()
    val exitSpec: FiniteAnimationSpec<Float> = MaterialTheme.motionScheme.fastEffectsSpec()
    return remember(enterSpec, exitSpec) {
        val fade: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
            fadeIn(enterSpec) togetherWith fadeOut(exitSpec)
        }
        RustHubNavTransitions(
            push = { fade().apply { targetContentZIndex = 1f } },
            pop = { fade().apply { targetContentZIndex = -1f } },
            predictivePop = { _ -> fade().apply { targetContentZIndex = -1f } },
        )
    }
}
