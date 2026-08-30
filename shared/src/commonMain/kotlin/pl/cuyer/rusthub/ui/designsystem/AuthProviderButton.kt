package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ui.theme.VkBrand
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AuthProvider

/**
 * Follows the in-app theme (not the system one) so the buttons stay
 * brand-compliant when the user forces light or dark in Settings.
 */
@Composable
private fun appIsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Provider sign-in button styled to each vendor's brand guidelines:
 * Google per the 2023 branding spec (white / #131314 surfaces with the
 * official outline colors, untinted multicolor G), Apple per the HIG
 * (black-on-white or white-on-black, logo matching the label color), VK in
 * its brand blue.
 */
@Composable
fun AuthProviderButton(
    provider: AuthProvider,
    text: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onClick: () -> Unit,
) {
    val dark = appIsDark()
    val style = provider.buttonStyle(dark)
    SignProviderButton(
        image = getImageByFileName(provider.iconName()),
        contentDescription = provider.logoDescription(),
        text = text,
        modifier = modifier,
        isLoading = isLoading,
        backgroundColor = style.background,
        contentColor = style.content,
        tint = style.iconTint,
        border = style.border?.let { BorderStroke(1.dp, it) },
        onClick = onClick,
    )
}

private fun AuthProvider.buttonStyle(dark: Boolean): AuthProviderButtonStyle = when (this) {
    AuthProvider.GOOGLE ->
        if (dark) {
            AuthProviderButtonStyle(
                background = Color(0xFF131314),
                content = Color(0xFFE3E3E3),
                border = Color(0xFF8E918F),
            )
        } else {
            AuthProviderButtonStyle(
                background = Color.White,
                content = Color(0xFF1F1F1F),
                border = Color(0xFF747775),
            )
        }

    AuthProvider.APPLE ->
        if (dark) {
            AuthProviderButtonStyle(
                background = Color.White,
                content = Color.Black,
                iconTint = Color.Black,
            )
        } else {
            AuthProviderButtonStyle(
                background = Color.Black,
                content = Color.White,
                iconTint = Color.White,
            )
        }

    AuthProvider.VK -> AuthProviderButtonStyle(
        background = VkBrand,
        content = Color.White,
    )

    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> AuthProviderButtonStyle(
        background = Color.Black,
        content = Color.White,
    )
}

private fun AuthProvider.iconName(): String = when (this) {
    AuthProvider.GOOGLE -> "ic_google"
    AuthProvider.VK -> "ic_vk"
    AuthProvider.APPLE -> "ic_apple"
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> "ic_mail"
}

@Composable
private fun AuthProvider.logoDescription(): String = when (this) {
    AuthProvider.GOOGLE -> stringResource(SharedRes.strings.google_logo)
    AuthProvider.VK -> stringResource(SharedRes.strings.vk_logo)
    AuthProvider.APPLE -> stringResource(SharedRes.strings.apple_logo)
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> ""
}

private data class AuthProviderButtonStyle(
    val background: Color,
    val content: Color,
    val border: Color? = null,
    val iconTint: Color? = null,
)
