package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * Theme-driven fade for AnimatedContent. Composable so it can read
 * [MaterialTheme.motionScheme]; capture it before a non-composable
 * transitionSpec lambda: `val fade = defaultFadeTransition()`.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun defaultFadeTransition(): ContentTransform {
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    return fadeIn(animationSpec = spec) togetherWith fadeOut(animationSpec = spec)
}
