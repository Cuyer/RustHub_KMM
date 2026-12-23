package pl.cuyer.rusthub.ui.designsystem

import dev.icerock.moko.resources.ImageResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import pl.cuyer.rusthub.ui.util.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing

private const val DISABLED_ALPHA = 0.5f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignProviderButton(
    modifier: Modifier = Modifier,
    image: ImageResource,
    contentDescription: String,
    text: String,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    tint: Color? = null,
    border: BorderStroke? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    AppButton(
        enabled = enabled,
        isLoading = isLoading,
        onClick = onClick,
        border = border,
        // The colours below are the vendor's in every state, so only this tells a button
        // that is off from one that is not.
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        colors = ButtonDefaults.elevatedButtonColors(
            containerColor = backgroundColor,
            contentColor = contentColor,
            disabledContainerColor = backgroundColor,
            disabledContentColor = contentColor
        ),
        loadingIndicator = {
            LoadingIndicator(
                color = contentColor,
                modifier = Modifier.size(24.dp)
            )
        }
    ) {
        tint?.let {
            Icon(
                painter = painterResource(image),
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
                tint = it
            )
        } ?: run {
            Image(
                painter = painterResource(image),
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(spacing.xxmedium))
        Text(
            text = text
        )
    }
}

