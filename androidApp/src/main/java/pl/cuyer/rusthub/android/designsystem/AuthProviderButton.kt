package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.VkBrand
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AuthProvider

@Composable
fun AuthProviderButton(
    provider: AuthProvider,
    text: String,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = provider.buttonColors()
    SignProviderButton(
        image = getImageByFileName(provider.iconName()).drawableResId,
        contentDescription = provider.logoDescription(),
        text = text,
        modifier = modifier,
        isLoading = isLoading,
        backgroundColor = colors.background,
        contentColor = colors.content,
        onClick = onClick,
    )
}

@Composable
private fun AuthProvider.buttonColors(): AuthProviderButtonColors {
    return when (this) {
        AuthProvider.GOOGLE -> AuthProviderButtonColors(
            background = if (isSystemInDarkTheme()) Color.White else Color.Black,
            content = if (isSystemInDarkTheme()) Color.Black else Color.White,
        )
        AuthProvider.VK -> AuthProviderButtonColors(
            background = VkBrand,
            content = Color.White,
        )
        // Apple sign-in is iOS-only; RemoteConfig keeps APPLE off the Android UI,
        // so it shares the inert branch rather than needing Android assets.
        AuthProvider.APPLE,
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> AuthProviderButtonColors(
            background = Color.Black,
            content = Color.White,
        )
    }
}

private fun AuthProvider.iconName(): String {
    return when (this) {
        AuthProvider.GOOGLE -> "ic_google"
        AuthProvider.VK -> "ic_vk"
        // Apple sign-in is iOS-only; RemoteConfig keeps APPLE off the Android UI,
        // so it shares the inert branch rather than needing Android assets.
        AuthProvider.APPLE,
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> "ic_mail"
    }
}

@Composable
private fun AuthProvider.logoDescription(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.google_logo.resourceId)
        AuthProvider.VK -> stringResource(SharedRes.strings.vk_logo.resourceId)
        // Apple sign-in is iOS-only; RemoteConfig keeps APPLE off the Android UI,
        // so it shares the inert branch rather than needing Android assets.
        AuthProvider.APPLE,
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}

private data class AuthProviderButtonColors(
    val background: Color,
    val content: Color,
)
