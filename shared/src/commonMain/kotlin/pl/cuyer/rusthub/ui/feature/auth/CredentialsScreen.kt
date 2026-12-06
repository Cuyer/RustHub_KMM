package pl.cuyer.rusthub.ui.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import pl.cuyer.rusthub.ui.designsystem.AppAdaptiveTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.account
import pl.cuyer.rusthub.continue_further
import pl.cuyer.rusthub.continue_with_apple
import pl.cuyer.rusthub.continue_with_google
import pl.cuyer.rusthub.continue_with_vk
import pl.cuyer.rusthub.create_new_account
import pl.cuyer.rusthub.enter_your_password
import pl.cuyer.rusthub.enter_your_username
import pl.cuyer.rusthub.forgot_password
import pl.cuyer.rusthub.google_sign_in_disabled
import pl.cuyer.rusthub.ic_padlock
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.padlock_icon
import pl.cuyer.rusthub.password
import pl.cuyer.rusthub.protect_your_account_by_providing_a_strong_password
import pl.cuyer.rusthub.this_rust_hub_account_is_already_connected_with_social_account
import pl.cuyer.rusthub.use_your_password_to_sign_in_to_an_existing_account
import pl.cuyer.rusthub.username
import pl.cuyer.rusthub.vk_sign_in_disabled
import pl.cuyer.rusthub.welcome_back
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppSecureTextField
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButton
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButtonsShimmer
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.keyboardAsState
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isSocial
import pl.cuyer.rusthub.presentation.features.auth.credentials.CredentialsAction
import pl.cuyer.rusthub.presentation.features.auth.credentials.CredentialsState
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

private enum class CredentialsSocialAuthState {
    Loading,
    Enabled,
    Disabled,
}

@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun CredentialsScreen(
    state: State<CredentialsState>,
    onAction: (CredentialsAction) -> Unit,
) {
    val currentState = state.value
    val focusManager = LocalFocusManager.current
    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    // Expanded (840dp), not Medium (600dp): a 411x891dp phone in landscape is
    // ~891dp wide, so `>= Medium` sent every landscape phone down the two-pane
    // branch, where the static pane has no scroll and clipped the headline with
    // no way to reach it. Onboarding, Settings and Subscription already gate on
    // Expanded; these four were the odd ones out.
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                title = { Text(
                    text = stringResource(SharedRes.strings.account),
                    style = MaterialTheme.typography.titleLargeEmphasized
                ) },
                colors = appTopAppBarColors(),
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(CredentialsAction.OnNavigateUp) },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(SharedRes.strings.navigate_up)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .fillMaxSize()
                // See OnboardingScreen's OnboardingContent for why this is
                // `pointerInput` rather than `clickable + hideFromAccessibility()`.
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            CredentialsContent(
                email = currentState.email,
                userExists = currentState.userExists,
                provider = currentState.provider,
                username = currentState.username,
                password = currentState.password,
                usernameError = currentState.usernameError,
                passwordError = currentState.passwordError,
                isLoading = currentState.isLoading,
                loadingAuthProvider = currentState.loadingAuthProvider,
                isVerifyingDevice = currentState.isVerifyingDevice,
                isSocialAuthConfigResolved = currentState.isSocialAuthConfigResolved,
                availableSocialAuthProviders = currentState.availableSocialAuthProviders,
                isExpanded = isTabletMode,
                onAction = onAction,
            )
        }
    }
}

@Composable
private fun CredentialsStaticContent(
    modifier: Modifier = Modifier,
    email: String,
    userExists: Boolean,
    provider: AuthProvider?
) {
    AuthPanel(
        modifier = modifier,
        accented = true,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        AuthHeroImage(
            painter = painterResource(SharedRes.images.ic_padlock),
            contentDescription = stringResource(SharedRes.strings.padlock_icon),
        )
        Text(
            modifier = Modifier.semantics { heading() },
            text = if (userExists) {
                stringResource(SharedRes.strings.welcome_back)
            } else {
                stringResource(SharedRes.strings.create_new_account)
            },
            style = MaterialTheme.typography.headlineMediumEmphasized,
        )
        if (userExists && provider?.isSocial != true) {
            Text(
                text = stringResource(SharedRes.strings.enter_your_password),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = if (userExists && provider?.isSocial == true) {
                stringResource(SharedRes.strings.this_rust_hub_account_is_already_connected_with_social_account)
            } else if (userExists) {
                stringResource(SharedRes.strings.use_your_password_to_sign_in_to_an_existing_account)
            } else {
                stringResource(SharedRes.strings.protect_your_account_by_providing_a_strong_password)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = email, style = MaterialTheme.typography.bodyMediumEmphasized
        )
    }
}

@Composable
private fun rememberSyncedTextFieldState(
    value: String,
): TextFieldState {
    val state = rememberTextFieldState(value)
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}

@Composable
private fun CredentialsContent(
    email: String,
    userExists: Boolean,
    provider: AuthProvider?,
    username: String,
    password: String,
    usernameError: String?,
    passwordError: String?,
    isLoading: Boolean,
    loadingAuthProvider: AuthProvider?,
    isVerifyingDevice: Boolean,
    isSocialAuthConfigResolved: Boolean,
    availableSocialAuthProviders: ImmutableList<AuthProvider>,
    isExpanded: Boolean,
    onAction: (CredentialsAction) -> Unit,
) {
    // Hoisted above the isExpanded branch: rememberSaveable keys on composition
    // position, so the form composed under each branch got a *different* state,
    // and this screen only pushes field text to the ViewModel on submit.
    // Crossing the breakpoint wiped a half-typed username and password.
    val usernameState = rememberSyncedTextFieldState(username)
    val passwordState = rememberSyncedTextFieldState(password)
    if (isExpanded) {
        Row(
            modifier = Modifier
                .widthIn(max = AuthExpandedMaxWidth)
                .fillMaxSize()
                .padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CredentialsStaticContent(
                // Scrolls like the form beside it: the static pane held the
                // headline and explanatory copy with no scroll at all, so on a
                // short expanded window - or at a large font scale - the copy
                // was clipped with no way to reach it.
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                email = email,
                userExists = userExists,
                provider = provider,
            )
            CredentialsForm(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                userExists = userExists,
                provider = provider,
                usernameState = usernameState,
                passwordState = passwordState,
                usernameError = usernameError,
                passwordError = passwordError,
                isLoading = isLoading,
                loadingAuthProvider = loadingAuthProvider,
                isVerifyingDevice = isVerifyingDevice,
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                onAction = onAction,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .widthIn(max = AuthCompactMaxWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.medium),
        ) {
            CredentialsStaticContent(
                email = email,
                userExists = userExists,
                provider = provider,
            )
            CredentialsForm(
                userExists = userExists,
                provider = provider,
                usernameState = usernameState,
                passwordState = passwordState,
                usernameError = usernameError,
                passwordError = passwordError,
                isLoading = isLoading,
                loadingAuthProvider = loadingAuthProvider,
                isVerifyingDevice = isVerifyingDevice,
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                onAction = onAction,
            )
        }
    }
}


@Composable
private fun CredentialsForm(
    modifier: Modifier = Modifier,
    userExists: Boolean,
    provider: AuthProvider?,
    usernameState: TextFieldState,
    passwordState: TextFieldState,
    usernameError: String?,
    passwordError: String?,
    isLoading: Boolean,
    loadingAuthProvider: AuthProvider?,
    isVerifyingDevice: Boolean,
    isSocialAuthConfigResolved: Boolean,
    availableSocialAuthProviders: ImmutableList<AuthProvider>,
    onAction: (CredentialsAction) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val latestAction = rememberUpdatedState(onAction)
    val submitAction = remember(focusManager) {
        {
            focusManager.clearFocus()
            latestAction.value(CredentialsAction.OnUsernameChange(usernameState.text.toString()))
            latestAction.value(CredentialsAction.OnPasswordChange(passwordState.text.toString()))
            latestAction.value(CredentialsAction.OnSubmit)
        }
    }

    AuthPanel(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        val keyboardState = keyboardAsState()
        if (userExists && provider?.isSocial == true) {
            val socialAuthState = when {
                !isSocialAuthConfigResolved -> CredentialsSocialAuthState.Loading
                provider in availableSocialAuthProviders -> CredentialsSocialAuthState.Enabled
                else -> CredentialsSocialAuthState.Disabled
            }

            val fadeTransition = defaultFadeTransition()
            AnimatedContent(
                targetState = socialAuthState,
                transitionSpec = { fadeTransition },
                label = "credentials-social-auth-section",
            ) { sectionState ->
                when (sectionState) {
                    CredentialsSocialAuthState.Loading -> {
                        AuthProviderButtonsShimmer(buttonCount = 1)
                    }

                    CredentialsSocialAuthState.Enabled -> {
                        AuthProviderButton(
                            provider = provider,
                            text = provider.continueText(),
                            modifier = Modifier.fillMaxWidth(),
                            isLoading = loadingAuthProvider == provider,
                        ) {
                            focusManager.clearFocus()
                            onAction(CredentialsAction.OnSocialLogin(provider))
                        }
                    }

                    CredentialsSocialAuthState.Disabled -> {
                        Text(
                            text = provider.signInDisabledText(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            DeviceVerificationNote(visible = { isVerifyingDevice && loadingAuthProvider != null })
        } else {
            if (!userExists) {
                AppTextField(
                    requestFocus = true,
                    textFieldState = usernameState,
                    labelText = stringResource(SharedRes.strings.username),
                    placeholderText = stringResource(SharedRes.strings.enter_your_username),
                    isError = usernameError != null,
                    errorText = usernameError,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Text,
                    contentType = ContentType.Username,
                    imeAction = ImeAction.Next,
                    keyboardState = keyboardState,
                )
            }
            AppSecureTextField(
                requestFocus = userExists,
                textFieldState = passwordState,
                labelText = stringResource(SharedRes.strings.password),
                contentType = ContentType.Password,
                placeholderText = stringResource(SharedRes.strings.enter_your_password),
                onSubmit = submitAction,
                isError = passwordError != null,
                errorText = passwordError,
                modifier = Modifier.fillMaxWidth(),
                // Constant: switching Send/Done per keystroke restarts the IME
                // session and the keyboard visibly flaps, and reading the field
                // text here subscribed this whole form to every character typed.
                // Incomplete input is a no-op in onSubmit. Every other auth
                // screen already pins this - ChangePasswordScreen:263,
                // DeleteAccountScreen:292, UpgradeAccountScreen:422,
                // ResetPasswordScreen:270 - and carries the same note.
                imeAction = ImeAction.Send,
                keyboardState = keyboardState,
            )
            if (userExists) {
                AppTextButton(
                    modifier = Modifier.align(Alignment.End),
                    onClick = {
                        focusManager.clearFocus()
                        onAction(CredentialsAction.OnForgotPassword)
                    },
                ) {
                    Text(stringResource(SharedRes.strings.forgot_password))
                }
            }
        }
        if (provider?.isSocial != true) {
            SubmitButton(
                usernameState = usernameState,
                passwordState = passwordState,
                userExists = userExists,
                isLoading = isLoading,
                onSubmit = submitAction,
            )
            DeviceVerificationNote(visible = { isVerifyingDevice && isLoading })
        }
    }
}

@Composable
private fun SubmitButton(
    usernameState: TextFieldState,
    passwordState: TextFieldState,
    userExists: Boolean,
    isLoading: Boolean,
    onSubmit: () -> Unit,
) {
    // Keyed on [userExists]: it is a plain parameter, not snapshot state, so a
    // keyless remember would freeze the value captured on first composition.
    val buttonEnabled by remember(userExists) {
        derivedStateOf {
            userExists && passwordState.text.isNotBlank() ||
                (!userExists && usernameState.text.isNotBlank() && passwordState.text.isNotBlank())
        }
    }

    AppFilledButton(
        onClick = onSubmit,
        isLoading = isLoading,
        enabled = buttonEnabled,
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        Text(stringResource(SharedRes.strings.continue_further))
    }
}

@Composable
private fun AuthProvider.continueText(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.continue_with_google)
        AuthProvider.VK -> stringResource(SharedRes.strings.continue_with_vk)
        AuthProvider.APPLE -> stringResource(SharedRes.strings.continue_with_apple)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}

@Composable
private fun AuthProvider.signInDisabledText(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.google_sign_in_disabled)
        AuthProvider.VK -> stringResource(SharedRes.strings.vk_sign_in_disabled)
        // Apple sign-in is iOS-only; RemoteConfig keeps APPLE off the Android UI,
        // so it shares the inert branch rather than needing Android assets.
        AuthProvider.APPLE,
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}
