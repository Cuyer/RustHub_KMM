package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.StatusOffline
import pl.cuyer.rusthub.android.theme.StatusOnline
import pl.cuyer.rusthub.android.theme.spacing

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulsatingCircle(
    modifier: Modifier = Modifier,
    isOnline: Boolean
) {
    val pulse by rememberInfiniteTransition().animateFloat(
        initialValue = 1f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    val coreColor by animateColorAsState(
        targetValue = if (isOnline) StatusOnline else StatusOffline,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "presence-color",
    )

    Canvas(
        modifier = modifier
            .size(12.dp)
    ) {
        val center = this.center
        val radius = size.minDimension / 2f

        drawCircle(
            color = coreColor.copy(alpha = 0.3f),
            radius = radius * pulse,
            center = center
        )

        drawCircle(
            color = coreColor,
            radius = radius * 0.6f,
            center = center
        )
    }
}

@Composable
@Preview
private fun PulsatingCirclePreview() {
    RustHubTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.small)) {
            PulsatingCircle(isOnline = true)
            PulsatingCircle(isOnline = false)
        }
    }
}
