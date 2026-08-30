package pl.cuyer.rusthub.ui.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith

/**
 * Explicit push/pop transitions. Nav3's defaults read as an unstructured
 * cross-fade between screens; these give the platform-conventional horizontal
 * slide (push: new screen slides in from the trailing edge over a parallaxed
 * old one; pop: the reverse), which also matches what an iOS edge swipe-back
 * animates through.
 */
private const val DURATION_MS = 300
private const val PARALLAX_DIVISOR = 4

val pushTransition: ContentTransform =
    (slideInHorizontally(tween(DURATION_MS)) { it } + fadeIn(tween(DURATION_MS))) togetherWith
        (slideOutHorizontally(tween(DURATION_MS)) { -it / PARALLAX_DIVISOR } + fadeOut(tween(DURATION_MS)))

val popTransition: ContentTransform =
    (slideInHorizontally(tween(DURATION_MS)) { -it / PARALLAX_DIVISOR } + fadeIn(tween(DURATION_MS))) togetherWith
        (slideOutHorizontally(tween(DURATION_MS)) { it } + fadeOut(tween(DURATION_MS)))
