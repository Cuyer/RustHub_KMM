package pl.cuyer.rusthub.ui.feature.auth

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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.e_mail
import pl.cuyer.rusthub.enter_your_e_mail
import pl.cuyer.rusthub.enter_your_e_mail_to_receive_password_reset_link
import pl.cuyer.rusthub.forgot_password_icon
import pl.cuyer.rusthub.ic_padlock
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.reset_password
import pl.cuyer.rusthub.send_email
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.keyboardAsState
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordAction
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordState
import pl.cuyer.rusthub.ui.util.rememberWindowSizeClass

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun ResetPasswordScreen(
    onNavigateUp: () -> Unit,
    state: State<ResetPasswordState>,
    onAction: (ResetPasswordAction) -> Unit
) {

    val activity = rememberPlatformActivity()
    val windowSizeClass = rememberWindowSizeClass()
    // Expanded (840dp), not Medium (600dp): a 411x891dp phone in landscape is
    // ~891dp wide, so `>= Medium` sent every landscape phone down the two-pane
    // branch, where the static pane has no scroll and clipped the headline with
    // no way to reach it. Onboarding, Settings and Subscription already gate on
    // Expanded; these four were the odd ones out.
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded
    val focusManager = LocalFocusManager.current

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            AppAdaptiveTopAppBar(
                title = { Text(
                    text = stringResource(SharedRes.strings.reset_password),
                    style = MaterialTheme.typography.titleLargeEmphasized
                ) },
                colors = appTopAppBarColors(),
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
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
        val currentState = state.value
        // Hoisted above the compact/expanded branch: rememberSaveable keys on
        // composition position, so a state created inside each branch is a
        // different state, and this screen only pushes the field to the
        // ViewModel on submit. Crossing the breakpoint wiped a half-typed email.
        val emailState = rememberSyncedTextFieldState(currentState.email)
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
                ResetPasswordScreenExpanded(
                    emailState = emailState,
                    modifier = Modifier
                        .widthIn(max = AuthExpandedMaxWidth)
                        .fillMaxSize()
                        .padding(spacing.medium),
                    emailError = currentState.emailError,
                    isLoading = currentState.isLoading,
                    onAction = onAction,
                )
            } else {
                ResetPasswordScreenCompact(
                    emailState = emailState,
                    modifier = Modifier
                        .widthIn(max = AuthCompactMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.medium),
                    emailError = currentState.emailError,
                    isLoading = currentState.isLoading,
                    onAction = onAction,
                )
            }
        }
    }
}

@Composable
private fun ResetPasswordScreenCompact(
    emailState: TextFieldState,
    modifier: Modifier = Modifier,
    emailError: String?,
    isLoading: Boolean,
    onAction: (ResetPasswordAction) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val latestAction = rememberUpdatedState(onAction)
    val sendAction = remember(focusManager) {
        {
            focusManager.clearFocus()
            latestAction.value(ResetPasswordAction.OnEmailChange(emailState.text.toString()))
            latestAction.value(ResetPasswordAction.OnSend)
        }
    }
    val buttonEnabled by remember {
        derivedStateOf { emailState.text.isNotBlank() }
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        ResetPasswordStaticContent()
        AuthPanel(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
            ResetPasswordField(
                emailState = emailState,
                emailError = emailError,
                onSubmit = sendAction,
            )
            AppFilledButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = buttonEnabled,
                isLoading = isLoading,
                onClick = sendAction,
            ) { Text(stringResource(SharedRes.strings.send_email)) }
        }
    }
}

@Composable
private fun ResetPasswordScreenExpanded(
    emailState: TextFieldState,
    modifier: Modifier = Modifier,
    emailError: String?,
    isLoading: Boolean,
    onAction: (ResetPasswordAction) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val latestAction = rememberUpdatedState(onAction)
    val sendAction = remember(focusManager) {
        {
            focusManager.clearFocus()
            latestAction.value(ResetPasswordAction.OnEmailChange(emailState.text.toString()))
            latestAction.value(ResetPasswordAction.OnSend)
        }
    }
    val buttonEnabled by remember {
        derivedStateOf { emailState.text.isNotBlank() }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.large),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ResetPasswordStaticContent(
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
            ResetPasswordField(
                emailState = emailState,
                emailError = emailError,
                onSubmit = sendAction,
            )
            AppFilledButton(
                modifier = Modifier
                    .fillMaxWidth(),
                enabled = buttonEnabled,
                isLoading = isLoading,
                onClick = sendAction
            ) { Text(stringResource(SharedRes.strings.send_email)) }
        }
    }
}

@Composable
private fun ResetPasswordStaticContent(modifier: Modifier = Modifier) {
    AuthPanel(
        modifier = modifier,
        accented = true,
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        AuthHeroImage(
            painter = painterResource(SharedRes.images.ic_padlock),
            contentDescription = stringResource(SharedRes.strings.forgot_password_icon),
        )
        Text(
            text = stringResource(SharedRes.strings.enter_your_e_mail_to_receive_password_reset_link),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResetPasswordField(
    emailState: TextFieldState,
    emailError: String?,
    onSubmit: () -> Unit,
) {
    val keyboardState = keyboardAsState()
    AppTextField(
        requestFocus = true,
        textFieldState = emailState,
        labelText = stringResource(SharedRes.strings.e_mail),
        placeholderText = stringResource(SharedRes.strings.enter_your_e_mail),
        keyboardType = KeyboardType.Email,
        contentType = ContentType.EmailAddress,
        // Constant: switching Send/Done per keystroke restarts the IME session and the
        // keyboard visibly flaps. Blank input is handled in onSubmit instead.
        imeAction = ImeAction.Send,
        onSubmit = { if (emailState.text.isNotBlank()) onSubmit() },
        isError = emailError != null,
        errorText = emailError,
        modifier = Modifier.fillMaxWidth(),
        keyboardState = keyboardState
    )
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
