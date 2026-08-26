package pl.cuyer.rusthub.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingAction
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingState

/**
 * First real screen ported to Compose Multiplatform (W8).
 *
 * Deliberately stateless: it renders [OnboardingState] and emits
 * [OnboardingAction], exactly like the Android screen, so the shared
 * `OnboardingViewModel` drives both platforms unchanged.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingScreen(
    state: OnboardingState,
    onAction: (OnboardingAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringRes(SharedRes.strings.welcome_to_rusthub),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )

        OutlinedTextField(
            state = remembered(state.email),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringRes(SharedRes.strings.e_mail)) },
            isError = state.emailError != null,
            supportingText = state.emailError?.let { { Text(it) } },
        )

        Button(
            onClick = { onAction(OnboardingAction.OnContinueWithEmail) },
            enabled = state.email.isNotBlank() && !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isLoading) LoadingIndicator() else Text(stringRes(SharedRes.strings.continue_further))
        }

        SocialProviders(
            providers = state.availableSocialAuthProviders,
            loadingProvider = state.loadingAuthProvider,
            onProvider = { onAction(OnboardingAction.OnSocialLogin(it)) },
        )

        TextButton(
            onClick = { onAction(OnboardingAction.OnContinueAsGuest) },
            enabled = !state.continueAsGuestLoading,
        ) {
            Text(stringRes(SharedRes.strings.continue_as_guest))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SocialProviders(
    providers: ImmutableList<AuthProvider>,
    loadingProvider: AuthProvider?,
    onProvider: (AuthProvider) -> Unit,
) {
    providers.forEach { provider ->
        OutlinedButton(
            onClick = { onProvider(provider) },
            enabled = loadingProvider == null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (loadingProvider == provider) {
                LoadingIndicator()
            } else {
                Text(provider.continueLabel())
            }
        }
    }
}

@Composable
private fun AuthProvider.continueLabel(): String = when (this) {
    AuthProvider.GOOGLE -> stringRes(SharedRes.strings.continue_with_google)
    AuthProvider.APPLE -> stringRes(SharedRes.strings.continue_with_apple)
    AuthProvider.VK -> stringRes(SharedRes.strings.continue_with_vk)
    AuthProvider.LOCAL,
    AuthProvider.ANONYMOUS -> ""
}

/** Keeps the text field in sync with state without owning it. */
@Composable
private fun remembered(value: String): TextFieldState =
    androidx.compose.runtime.remember(value) { TextFieldState(value) }
