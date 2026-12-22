package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import dev.icerock.moko.resources.ImageResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.apple_logo
import pl.cuyer.rusthub.google_logo
import pl.cuyer.rusthub.ic_apple
import pl.cuyer.rusthub.ic_google
import pl.cuyer.rusthub.ic_mail
import pl.cuyer.rusthub.ic_vk
import pl.cuyer.rusthub.vk_logo
import pl.cuyer.rusthub.ui.theme.VkBrand
import pl.cuyer.rusthub.ui.theme.isAppInDarkTheme
import pl.cuyer.rusthub.domain.model.AuthProvider

/**
 * Follows the in-app theme (not the system one) so the buttons stay
 * brand-compliant when the user forces light or dark in Settings. Shared with
 * the semantic colour accessors in ExtendedColors.kt, which need the same
 * answer for the same reason.
 */
@Composable
private fun appIsDark(): Boolean = isAppInDarkTheme()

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
    enabled: Boolean = true,
    isLoading: Boolean = false,
    onClick: () -> Unit,
) {
    val dark = appIsDark()
    val scheme = MaterialTheme.colorScheme
    val style = provider.buttonStyle(
        dark = dark,
        unbrandedContainer = scheme.primary,
        unbrandedContent = scheme.onPrimary,
    )
    SignProviderButton(
        image = provider.icon(),
        contentDescription = provider.logoDescription(),
        text = text,
        modifier = modifier,
        enabled = enabled,
        isLoading = isLoading,
        backgroundColor = style.background,
        contentColor = style.content,
        tint = style.iconTint,
        border = style.border?.let { BorderStroke(1.dp, it) },
        onClick = onClick,
    )
}

/**
 * Google, Apple and VK carry literal brand colours because their sign-in
 * guidelines mandate them. [unbrandedContainer] / [unbrandedContent] cover the
 * providers that mandate nothing — email and guest — and are handed the theme's
 * own primary role rather than a hard-coded black slab.
 */
private fun AuthProvider.buttonStyle(
    dark: Boolean,
    unbrandedContainer: Color,
    unbrandedContent: Color,
): AuthProviderButtonStyle = when (this) {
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

    // Not brand-mandated, unlike the three above. The old hard black measured
    // 1.11:1 against the dark scheme's #12100D background, so the button had no
    // visible boundary at all (WCAG 1.4.11 wants 3:1), and read as a foreign
    // slab among the sand-coloured Material buttons in light. The primary role
    // is 7.17:1 against the light background and 11.11:1 against the dark one,
    // and carries onPrimary at 7.81:1 / 7.64:1.
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> AuthProviderButtonStyle(
        background = unbrandedContainer,
        content = unbrandedContent,
    )
}

private fun AuthProvider.icon(): ImageResource = when (this) {
    AuthProvider.GOOGLE -> SharedRes.images.ic_google
    AuthProvider.VK -> SharedRes.images.ic_vk
    AuthProvider.APPLE -> SharedRes.images.ic_apple
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> SharedRes.images.ic_mail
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
