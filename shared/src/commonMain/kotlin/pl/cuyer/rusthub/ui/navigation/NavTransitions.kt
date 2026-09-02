@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import pl.cuyer.rusthub.ui.util.prefersReducedMotion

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
 * Android.
 *
 * Expressive since 2026-09-02 (it was fade-through, and read as a switch):
 *  * PUSH: the incoming screen rises from a tenth of its height on the default
 *    spatial spring, fading in on the effects spring, while the outgoing one
 *    fades on the fast spring and stays put underneath. The spring's small
 *    overshoot is what makes it a screen arriving rather than a slide.
 *  * POP: the reverse — the popped screen drops out and fades, above; the one
 *    it uncovers fades back up where it was.
 *  * PREDICTIVE BACK: the screen under the gesture scales toward its centre and
 *    fades as the finger travels, the way Material's predictive back does, and
 *    the previous screen settles from a hair smaller.
 * A reader who asked the OS for less motion gets the fade-through back:
 * alphas over the background, nothing moving.
 */
@Composable
fun rememberRustHubNavTransitions(): RustHubNavTransitions {
    val motion = MaterialTheme.motionScheme
    val spatial: FiniteAnimationSpec<IntOffset> = motion.defaultSpatialSpec()
    val spatialScale: FiniteAnimationSpec<Float> = motion.defaultSpatialSpec()
    val enterFade: FiniteAnimationSpec<Float> = motion.defaultEffectsSpec()
    val exitFade: FiniteAnimationSpec<Float> = motion.fastEffectsSpec()
    val reduceMotion = prefersReducedMotion()
    return remember(spatial, spatialScale, enterFade, exitFade, reduceMotion) {
        val fade: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
            fadeIn(enterFade) togetherWith fadeOut(exitFade)
        }
        if (reduceMotion) {
            RustHubNavTransitions(
                push = { fade().apply { targetContentZIndex = 1f } },
                pop = { fade().apply { targetContentZIndex = -1f } },
                predictivePop = { _ -> fade().apply { targetContentZIndex = -1f } },
            )
        } else {
            RustHubNavTransitions(
                push = {
                    ((slideInVertically(spatial) { it / 10 } + fadeIn(enterFade)) togetherWith
                        fadeOut(exitFade)).apply { targetContentZIndex = 1f }
                },
                pop = {
                    (fadeIn(enterFade) togetherWith
                        (slideOutVertically(spatial) { it / 10 } + fadeOut(exitFade)))
                        .apply { targetContentZIndex = -1f }
                },
                predictivePop = { _ ->
                    ((fadeIn(enterFade) + scaleIn(spatialScale, initialScale = 0.96f)) togetherWith
                        (scaleOut(spatialScale, targetScale = 0.9f) + fadeOut(exitFade)))
                        .apply { targetContentZIndex = -1f }
                },
            )
        }
    }
}
