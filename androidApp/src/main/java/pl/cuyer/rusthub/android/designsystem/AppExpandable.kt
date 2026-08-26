package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * App-standard expand/collapse chevron. All discrete UI motion comes from the active
 * Material motion scheme so expressive and reduced-motion configurations stay aligned.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppExpandCollapseChevron(
    expanded: Boolean,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "expand-collapse-chevron",
    )
    Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = contentDescription,
        // Lambda-form graphicsLayer reads the animated value in the Draw phase, so the
        // rotation animates without recomposing the icon each frame (same pattern as the
        // chevron in ServerDetailsScreen).
        modifier = modifier.graphicsLayer { rotationZ = rotation },
    )
}

/** Theme-driven companion transition for content controlled by [AppExpandCollapseChevron]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppExpandableContent(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(
        visible = expanded,
        modifier = modifier,
        enter = expandVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) + fadeIn(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = shrinkVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        ) + fadeOut(animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec()),
    ) {
        content()
    }
}
