package pl.cuyer.rusthub.ui.feature.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.continue_with_apple
import pl.cuyer.rusthub.continue_with_google
import pl.cuyer.rusthub.continue_with_vk
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.verifying_device
import pl.cuyer.rusthub.ui.theme.spacing

internal val AuthCompactMaxWidth = 600.dp
internal val AuthExpandedMaxWidth = 1100.dp

/**
 * Shared visual language for account flows: a low, square-edged tonal panel with an optional
 * Rust-orange rail. Interactive expressiveness remains on the controls rather than permanently
 * rounding every container.
 */
@Composable
internal fun AuthPanel(
    modifier: Modifier = Modifier,
    accented: Boolean = false,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accentColor = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (accented) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Column(
            modifier = Modifier
                .drawBehind {
                    if (accented) {
                        drawRect(
                            color = accentColor,
                            size = size.copy(width = 3.dp.toPx()),
                        )
                    }
                }
                .padding(
                    start = if (accented) spacing.large else spacing.medium,
                    top = spacing.medium,
                    end = spacing.medium,
                    bottom = spacing.medium,
                ),
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

/**
 * Hero illustration for account flows. Monochrome icons (e.g. `ic_padlock`,
 * `ic_rocket`) are rendered tinted so they inherit the container's on-color.
 * Multicolor illustrations (e.g. `ic_mail`) must set [tinted] to `false`,
 * otherwise the single tint flattens every colour into one silhouette and the
 * shape becomes unreadable.
 */
@Composable
internal fun AuthHeroImage(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tinted: Boolean = true,
) {
    Surface(
        modifier = modifier.size(72.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            if (tinted) {
                Icon(
                    painter = painter,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            } else {
                Image(
                    painter = painter,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
    }
}

/**
 * Shown under a sign-in button whose request is still waiting for an App Check token.
 * The button already spins; this line says why it is taking a while, since a cold Play
 * Integrity attestation can take most of a minute. Polite live region, so TalkBack and
 * VoiceOver announce it once instead of the user hearing nothing for that long.
 */
@Composable
internal fun DeviceVerificationNote(
    visible: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible(),
        modifier = modifier.fillMaxWidth(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Text(
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            text = stringResource(SharedRes.strings.verifying_device),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun AuthProvider.continueText(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.continue_with_google)
        AuthProvider.VK -> stringResource(SharedRes.strings.continue_with_vk)
        AuthProvider.APPLE -> stringResource(SharedRes.strings.continue_with_apple)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}
