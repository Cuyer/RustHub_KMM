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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.already_have_account_sign_in
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.e_mail
import pl.cuyer.rusthub.enter_password
import pl.cuyer.rusthub.enter_username
import pl.cuyer.rusthub.enter_your_e_mail
import pl.cuyer.rusthub.existing_account_message
import pl.cuyer.rusthub.existing_account_sign_in
import pl.cuyer.rusthub.existing_account_title
import pl.cuyer.rusthub.ic_rocket
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.password
import pl.cuyer.rusthub.provide_credentials_or_connect_google_account_to_upgrade
import pl.cuyer.rusthub.upgrade
import pl.cuyer.rusthub.upgrade_account
import pl.cuyer.rusthub.upgrade_with_apple
import pl.cuyer.rusthub.upgrade_with_google
import pl.cuyer.rusthub.upgrade_with_vk
import pl.cuyer.rusthub.username
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppSecureTextField
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButton
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButtonsShimmer
import pl.cuyer.rusthub.ui.designsystem.OrDivider
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.keyboardAsState
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.presentation.features.auth.upgrade.UpgradeAction
import pl.cuyer.rusthub.presentation.features.auth.upgrade.UpgradeState
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

private enum class UpgradeSocialAuthSectionState {
    Loading,
    Visible,
    Hidden,
}

@OptIn(
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun UpgradeAccountScreen(
    state: State<UpgradeState>,
    onAction: (UpgradeAction) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    // Expanded (840dp), not Medium (600dp): a 411x891dp phone in landscape is
    // ~891dp wide, so `>= Medium` sent every landscape phone down the two-pane
    // branch, where the static pane has no scroll and clipped the headline with
    // no way to reach it. Onboarding, Settings and Subscription already gate on
    // Expanded; these four were the odd ones out.
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded
    val currentState = state.value

    // The identity just proved already has an account, and this guest has
    // follows or subscriptions that would not carry over. The backend signs
    // empty guests in on its own; only the ones with something to lose get
    // asked.
    if (currentState.existingAccountProvider != null) {
        AlertDialog(
            onDismissRequest = { onAction(UpgradeAction.OnDismissExistingAccount) },
            title = { Text(text = stringResource(SharedRes.strings.existing_account_title)) },
            text = { Text(text = stringResource(SharedRes.strings.existing_account_message)) },
            confirmButton = {
                AppFilledButton(
                    onClick = { onAction(UpgradeAction.OnSignInToExistingAccount) },
                ) {
                    Text(stringResource(SharedRes.strings.existing_account_sign_in))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { onAction(UpgradeAction.OnDismissExistingAccount) }) {
                    Text(stringResource(SharedRes.strings.cancel))
                }
            },
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                title = { Text(
                    text = stringResource(SharedRes.strings.upgrade_account),
                    style = MaterialTheme.typography.titleLargeEmphasized
                ) },
                colors = appTopAppBarColors(),
                navigationIcon = {
                    IconButton(
                        onClick = { onAction(UpgradeAction.OnNavigateUp) },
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
        // Hoisted above the compact/expanded branch on purpose. rememberSaveable
        // keys on composition position, so a state created inside each branch is
        // a *different* state - and this screen only pushes field text to the
        // ViewModel on submit, so the incoming value is empty until then.
        // Crossing the breakpoint (unfolding a foldable, rotating a tablet)
        // therefore wiped a half-typed username and password.
        val usernameState = rememberSyncedTextFieldState(currentState.username)
        val emailState = rememberSyncedTextFieldState(currentState.email)
        val passwordState = rememberSyncedTextFieldState(currentState.password)
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            if (isTabletMode) {
                UpgradeScreenExpanded(
                    usernameState = usernameState,
                    usernameError = currentState.usernameError,
                    emailState = emailState,
                    emailError = currentState.emailError,
                    passwordState = passwordState,
                    passwordError = currentState.passwordError,
                    isLoading = currentState.isLoading,
                    loadingAuthProvider = currentState.loadingAuthProvider,
                    isSocialAuthConfigResolved = currentState.isSocialAuthConfigResolved,
                    availableSocialAuthProviders = currentState.availableSocialAuthProviders,
                    onAction = onAction
                )
            } else {
                UpgradeScreenCompact(
                    usernameState = usernameState,
                    usernameError = currentState.usernameError,
                    emailState = emailState,
                    emailError = currentState.emailError,
                    passwordState = passwordState,
                    passwordError = currentState.passwordError,
                    isLoading = currentState.isLoading,
                    loadingAuthProvider = currentState.loadingAuthProvider,
                    isSocialAuthConfigResolved = currentState.isSocialAuthConfigResolved,
                    availableSocialAuthProviders = currentState.availableSocialAuthProviders,
                    onAction = onAction
                )
            }
        }
    }
}

@Composable
private fun UpgradeScreenCompact(
    usernameState: TextFieldState,
    usernameError: String?,
    emailState: TextFieldState,
    emailError: String?,
    passwordState: TextFieldState,
    passwordError: String?,
    isLoading: Boolean,
    loadingAuthProvider: AuthProvider?,
    isSocialAuthConfigResolved: Boolean,
    availableSocialAuthProviders: ImmutableList<AuthProvider>,
    onAction: (UpgradeAction) -> Unit
) {
    val focusManager = LocalFocusManager.current

    val latestAction = rememberUpdatedState(onAction)
    val submitAction = remember(focusManager) {
        {
            focusManager.clearFocus()
            latestAction.value(UpgradeAction.OnUsernameChange(usernameState.text.toString()))
            latestAction.value(UpgradeAction.OnEmailChange(emailState.text.toString()))
            latestAction.value(UpgradeAction.OnPasswordChange(passwordState.text.toString()))
            latestAction.value(UpgradeAction.OnSubmit)
        }
    }
    Column(
        modifier = Modifier
            .widthIn(max = AuthCompactMaxWidth)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        UpgradeStaticContent()
        AuthPanel(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
            // Social first (2026-09-02): a provider tap is the one-tap upgrade,
            // the email form is the long way and comes last.
            UpgradeSocialAuthSection(
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                loadingAuthProvider = loadingAuthProvider,
                onAction = onAction,
            )
            UpgradeFields(
                usernameState = usernameState,
                usernameError = usernameError,
                emailState = emailState,
                emailError = emailError,
                passwordState = passwordState,
                passwordError = passwordError,
                onSubmit = submitAction,
            )
            SubmitButton(
                usernameState = usernameState,
                emailState = emailState,
                passwordState = passwordState,
                isLoading = isLoading,
                onSubmit = submitAction,
                onSignInInstead = {
                    latestAction.value(UpgradeAction.OnEmailChange(emailState.text.toString()))
                    latestAction.value(UpgradeAction.OnSignInInstead)
                },
            )
        }
    }
}

@Composable
private fun UpgradeScreenExpanded(
    usernameState: TextFieldState,
    usernameError: String?,
    emailState: TextFieldState,
    emailError: String?,
    passwordState: TextFieldState,
    passwordError: String?,
    isLoading: Boolean,
    loadingAuthProvider: AuthProvider?,
    isSocialAuthConfigResolved: Boolean,
    availableSocialAuthProviders: ImmutableList<AuthProvider>,
    onAction: (UpgradeAction) -> Unit
) {
    val focusManager = LocalFocusManager.current

    val latestAction = rememberUpdatedState(onAction)
    val submitAction = remember(focusManager) {
        {
            focusManager.clearFocus()
            latestAction.value(UpgradeAction.OnUsernameChange(usernameState.text.toString()))
            latestAction.value(UpgradeAction.OnEmailChange(emailState.text.toString()))
            latestAction.value(UpgradeAction.OnPasswordChange(passwordState.text.toString()))
            latestAction.value(UpgradeAction.OnSubmit)
        }
    }
    Row(
        modifier = Modifier
            .widthIn(max = AuthExpandedMaxWidth)
            .fillMaxSize()
            .padding(spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpgradeStaticContent(
            // Scrolls like the panel beside it; see CredentialsScreen.
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        )
        AuthPanel(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            // Social first (2026-09-02): a provider tap is the one-tap upgrade,
            // the email form is the long way and comes last.
            UpgradeSocialAuthSection(
                isSocialAuthConfigResolved = isSocialAuthConfigResolved,
                availableSocialAuthProviders = availableSocialAuthProviders,
                loadingAuthProvider = loadingAuthProvider,
                onAction = onAction,
            )
            UpgradeFields(
                usernameState = usernameState,
                usernameError = usernameError,
                emailState = emailState,
                emailError = emailError,
                passwordState = passwordState,
                passwordError = passwordError,
                onSubmit = submitAction,
            )
            SubmitButton(
                usernameState = usernameState,
                emailState = emailState,
                passwordState = passwordState,
                isLoading = isLoading,
                onSubmit = submitAction,
                onSignInInstead = {
                    latestAction.value(UpgradeAction.OnEmailChange(emailState.text.toString()))
                    latestAction.value(UpgradeAction.OnSignInInstead)
                },
            )
        }
    }
}

@Composable
private fun UpgradeSocialAuthSection(
    isSocialAuthConfigResolved: Boolean,
    availableSocialAuthProviders: ImmutableList<AuthProvider>,
    loadingAuthProvider: AuthProvider?,
    onAction: (UpgradeAction) -> Unit,
) {
    val sectionState = when {
        !isSocialAuthConfigResolved -> UpgradeSocialAuthSectionState.Loading
        availableSocialAuthProviders.isNotEmpty() -> UpgradeSocialAuthSectionState.Visible
        else -> UpgradeSocialAuthSectionState.Hidden
    }

    val fadeTransition = defaultFadeTransition()
    AnimatedContent(
        targetState = sectionState,
        transitionSpec = { fadeTransition },
        label = "upgrade-social-auth-section",
    ) { currentState ->
        when (currentState) {
            UpgradeSocialAuthSectionState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    AuthProviderButtonsShimmer()
                    OrDivider()
                }
            }

            UpgradeSocialAuthSectionState.Visible -> {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    UpgradeSocialAuthButtons(
                        providers = availableSocialAuthProviders,
                        loadingAuthProvider = loadingAuthProvider,
                        onAction = onAction,
                    )
                    OrDivider()
                }
            }

            UpgradeSocialAuthSectionState.Hidden -> Unit
        }
    }
}


@Composable
private fun UpgradeStaticContent(modifier: Modifier = Modifier) {
    AuthPanel(
        modifier = modifier,
        accented = true,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        AuthHeroImage(
            painter = painterResource(SharedRes.images.ic_rocket),
            // Decorative illustration; the text below carries the meaning.
            contentDescription = null,
        )
        Text(
            text = stringResource(SharedRes.strings.provide_credentials_or_connect_google_account_to_upgrade),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UpgradeFields(
    usernameState: TextFieldState,
    usernameError: String?,
    emailState: TextFieldState,
    emailError: String?,
    passwordState: TextFieldState,
    passwordError: String?,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        val keyboardState = keyboardAsState()
        AppTextField(
            // Email is the last option on this screen, after the social
            // buttons; focusing it on entry would raise the keyboard over them.
            requestFocus = false,
            textFieldState = usernameState,
            labelText = stringResource(SharedRes.strings.username),
            placeholderText = stringResource(SharedRes.strings.enter_username),
            isError = usernameError != null,
            errorText = usernameError,
            modifier = Modifier.fillMaxWidth(),
            imeAction = ImeAction.Next,
            keyboardType = KeyboardType.Text,
            contentType = ContentType.NewUsername,
            keyboardState = keyboardState,
        )
        AppTextField(
            textFieldState = emailState,
            labelText = stringResource(SharedRes.strings.e_mail),
            placeholderText = stringResource(SharedRes.strings.enter_your_e_mail),
            isError = emailError != null,
            errorText = emailError,
            modifier = Modifier.fillMaxWidth(),
            imeAction = ImeAction.Next,
            keyboardType = KeyboardType.Email,
            contentType = ContentType.EmailAddress,
            keyboardState = keyboardState,
        )
        AppSecureTextField(
            textFieldState = passwordState,
            labelText = stringResource(SharedRes.strings.password),
            contentType = ContentType.NewPassword,
            placeholderText = stringResource(SharedRes.strings.enter_password),
            onSubmit = {
                if (usernameState.text.isNotBlank() &&
                    emailState.text.isNotBlank() &&
                    passwordState.text.isNotBlank()
                ) {
                    onSubmit()
                }
            },
            isError = passwordError != null,
            errorText = passwordError,
            modifier = Modifier.fillMaxWidth(),
            // Constant: switching Send/Done per keystroke restarts the IME session and
            // the keyboard visibly flaps. Incomplete input is a no-op in onSubmit.
            imeAction = ImeAction.Send,
            keyboardState = keyboardState,
        )
    }
}

@Composable
private fun SubmitButton(
    usernameState: TextFieldState,
    emailState: TextFieldState,
    passwordState: TextFieldState,
    isLoading: Boolean,
    onSubmit: () -> Unit,
    onSignInInstead: () -> Unit,
) {
    val buttonEnabled by remember {
        derivedStateOf {
            usernameState.text.isNotBlank() &&
                emailState.text.isNotBlank() &&
                passwordState.text.isNotBlank()
        }
    }

    AppFilledButton(
        onClick = onSubmit,
        isLoading = isLoading,
        enabled = buttonEnabled,
        modifier = Modifier
            .fillMaxWidth(),
    ) { Text(stringResource(SharedRes.strings.upgrade)) }
    // A guest who already has an account gets here by habit; without this the
    // only way to the sign-in flow was to hit the e-mail collision first. Uses
    // the e-mail typed above, validated the same way submit validates it.
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        AppTextButton(onClick = onSignInInstead) {
            Text(stringResource(SharedRes.strings.already_have_account_sign_in))
        }
    }
}

@Composable
private fun UpgradeSocialAuthButtons(
    providers: ImmutableList<AuthProvider>,
    loadingAuthProvider: AuthProvider?,
    onAction: (UpgradeAction) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall)
    ) {
        providers.forEach { provider ->
            AuthProviderButton(
                provider = provider,
                text = provider.upgradeText(),
                modifier = Modifier.fillMaxWidth(),
                isLoading = loadingAuthProvider == provider,
                onClick = { onAction(UpgradeAction.OnSocialLogin(provider)) },
            )
        }
    }
}

@Composable
private fun AuthProvider.upgradeText(): String {
    return when (this) {
        AuthProvider.GOOGLE -> stringResource(SharedRes.strings.upgrade_with_google)
        AuthProvider.VK -> stringResource(SharedRes.strings.upgrade_with_vk)
        // Offered on iOS only (RemoteConfig keeps APPLE off the Android UI);
        // until 2026-09-02 this branch was "", so the button drew a bare logo.
        AuthProvider.APPLE -> stringResource(SharedRes.strings.upgrade_with_apple)
        AuthProvider.LOCAL,
        AuthProvider.ANONYMOUS -> ""
    }
}

@Composable
private fun rememberSyncedTextFieldState(value: String): TextFieldState {
    val state = rememberTextFieldState(value)
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    return state
}
