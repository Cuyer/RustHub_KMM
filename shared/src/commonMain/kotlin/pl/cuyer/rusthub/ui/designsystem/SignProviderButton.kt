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
import androidx.compose.ui.graphics.Color
import pl.cuyer.rusthub.ui.util.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.common.getImageByFileName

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
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    AppButton(
        isLoading = isLoading,
        onClick = onClick,
        border = border,
        modifier = modifier
            .fillMaxWidth(),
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

