package pl.cuyer.rusthub.android.feature.auth

import android.app.Activity
import androidx.activity.compose.LocalActivity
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
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppTextField
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.keyboardAsState
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordAction
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordState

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

    val activity = LocalActivity.current as Activity
    val windowSizeClass = calculateWindowSizeClass(activity)
    val isTabletMode = windowSizeClass.widthSizeClass >= WindowWidthSizeClass.Medium
    val focusManager = LocalFocusManager.current

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(
                    text = stringResource(SharedRes.strings.reset_password.resourceId),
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
                            contentDescription = stringResource(SharedRes.strings.navigate_up.resourceId)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val currentState = state.value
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
                    modifier = Modifier
                        .widthIn(max = AuthExpandedMaxWidth)
                        .fillMaxSize()
                        .padding(spacing.medium),
                    email = currentState.email,
                    emailError = currentState.emailError,
                    isLoading = currentState.isLoading,
                    onAction = onAction,
                )
            } else {
                ResetPasswordScreenCompact(
                    modifier = Modifier
                        .widthIn(max = AuthCompactMaxWidth)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.medium),
                    email = currentState.email,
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
    modifier: Modifier = Modifier,
    email: String,
    emailError: String?,
    isLoading: Boolean,
    onAction: (ResetPasswordAction) -> Unit,
) {
    val emailState = rememberSyncedTextFieldState(email)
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
            ) { Text(stringResource(SharedRes.strings.send_email.resourceId)) }
        }
    }
}

@Composable
private fun ResetPasswordScreenExpanded(
    modifier: Modifier = Modifier,
    email: String,
    emailError: String?,
    isLoading: Boolean,
    onAction: (ResetPasswordAction) -> Unit,
) {
    val emailState = rememberSyncedTextFieldState(email)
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
        ResetPasswordStaticContent(modifier = Modifier.weight(1f))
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
            ) { Text(stringResource(SharedRes.strings.send_email.resourceId)) }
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
            painter = painterResource(getImageByFileName("ic_padlock").drawableResId),
            contentDescription = stringResource(SharedRes.strings.forgot_password_icon.resourceId),
        )
        Text(
            text = stringResource(SharedRes.strings.enter_your_e_mail_to_receive_password_reset_link.resourceId),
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
        labelText = stringResource(SharedRes.strings.e_mail.resourceId),
        placeholderText = stringResource(SharedRes.strings.enter_your_e_mail.resourceId),
        keyboardType = KeyboardType.Email,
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
