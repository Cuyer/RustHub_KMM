package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListScreenScrollToTopFab(
    visible: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
) {
    // The FAB travels twice its own height on the way in; under "remove
    // animations" that large a translation is exactly what the setting is
    // there to suppress, so it cross-fades in place instead.
    val reduceMotion = prefersReducedMotion()
    val enter: EnterTransition = if (reduceMotion) {
        fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
    } else {
        slideInVertically(
            initialOffsetY = { it * 2 },
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) + scaleIn(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
    }
    val exit: ExitTransition = if (reduceMotion) {
        fadeOut(animationSpec = MaterialTheme.motionScheme.fastEffectsSpec())
    } else {
        slideOutVertically(
            targetOffsetY = { it * 2 },
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        )
    }
    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
    ) {
        FloatingActionButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = contentDescription,
                tint = contentColorFor(FloatingActionButtonDefaults.containerColor),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OfflineCachedBanner(
    visible: Boolean,
    text: String,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = prefersReducedMotion()
    val enter: EnterTransition = if (reduceMotion) {
        fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
    } else {
        slideInVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
    }
    val exit: ExitTransition = if (reduceMotion) {
        fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec())
    } else {
        slideOutVertically(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec())
    }
    AnimatedVisibility(
        visible = visible,
        enter = enter,
        exit = exit,
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = modifier
                .fillMaxWidth()
                .padding(top = spacing.xsmall)
                .background(MaterialTheme.colorScheme.secondary)
                // Losing the network changes what the list below is showing.
                // Sighted users get the banner sliding in; a screen reader user
                // got nothing at all until they happened to swipe back up here.
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
