package pl.cuyer.rusthub.ui.feature.auth

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.account_uses_apple_text
import pl.cuyer.rusthub.account_uses_apple_title
import pl.cuyer.rusthub.account_uses_vk_text
import pl.cuyer.rusthub.account_uses_vk_title
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.google_sign_in_disabled

/**
 * An account whose only sign-in this platform does not have: Apple's on Android, VK's on iPhone.
 * The texts name the platform that does have it and the other way in, a different e-mail.
 */
@Composable
internal fun otherPlatformAccountTitle(provider: AuthProvider): String? = when (provider) {
    AuthProvider.APPLE -> stringResource(SharedRes.strings.account_uses_apple_title)
    AuthProvider.VK -> stringResource(SharedRes.strings.account_uses_vk_title)
    // Every platform signs in with Google and with a password.
    AuthProvider.GOOGLE,
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun OtherPlatformAccountText(
    provider: AuthProvider,
    email: String,
    modifier: Modifier = Modifier,
) {
    val text = when (provider) {
        AuthProvider.APPLE -> stringResource(SharedRes.strings.account_uses_apple_text, email)
        AuthProvider.VK -> stringResource(SharedRes.strings.account_uses_vk_text, email)
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.google_sign_in_disabled)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> return
    }
    Text(
        text = text.withStrong(
            part = email,
            style = SpanStyle(
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = MaterialTheme.typography.bodyLargeEmphasized.fontWeight,
            ),
        ),
        modifier = modifier,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun String.withStrong(part: String, style: SpanStyle): AnnotatedString {
    val start = indexOf(part)
    return buildAnnotatedString {
        append(this@withStrong)
        if (start >= 0) addStyle(style, start, start + part.length)
    }
}
