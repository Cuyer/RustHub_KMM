package pl.cuyer.rusthub.android.feature.settings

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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppSecureTextField
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.keyboardAsState
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.presentation.features.auth.password.ChangePasswordAction
import pl.cuyer.rusthub.presentation.features.auth.password.ChangePasswordState

private val PasswordFormMaxWidth = 640.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChangePasswordScreen(
    onNavigateUp: () -> Unit,
    state: State<ChangePasswordState>,
    onAction: (ChangePasswordAction) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val oldState = rememberSyncedTextFieldState(state.value.oldPassword)
    val newState = rememberSyncedTextFieldState(state.value.newPassword)
    val latestAction = rememberUpdatedState(onAction)
    val submitAction = remember(focusManager, oldState, newState) {
        {
            focusManager.clearFocus()
            latestAction.value(
                ChangePasswordAction.OnOldPasswordChange(oldState.text.toString())
            )
            latestAction.value(
                ChangePasswordAction.OnNewPasswordChange(newState.text.toString())
            )
            latestAction.value(ChangePasswordAction.OnChange)
        }
    }
    val buttonEnabled by remember(oldState, newState) {
        derivedStateOf { oldState.text.isNotBlank() && newState.text.isNotBlank() }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = stringResource(SharedRes.strings.change_password.resourceId),
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateUp,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(
                                SharedRes.strings.navigate_up.resourceId
                            ),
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
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = PasswordFormMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                PasswordIntro()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(spacing.medium),
                    ) {
                        ChangePasswordFields(
                            oldPasswordState = oldState,
                            newPasswordState = newState,
                            oldPasswordError = state.value.oldPasswordError,
                            newPasswordError = state.value.newPasswordError,
                            onSubmit = submitAction,
                        )
                        AppFilledButton(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = buttonEnabled,
                            isLoading = state.value.isLoading,
                            onClick = submitAction,
                        ) {
                            Text(stringResource(SharedRes.strings.change_password.resourceId))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordIntro() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.padding(spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = MaterialTheme.shapes.extraSmall,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        modifier = Modifier.size(36.dp),
                        painter = painterResource(
                            getImageByFileName("ic_padlock").drawableResId
                        ),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Text(
                text = stringResource(
                    SharedRes.strings
                        .enter_your_current_password_and_pick_a_new_one.resourceId
                ),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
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

@Composable
private fun ChangePasswordFields(
    oldPasswordState: TextFieldState,
    newPasswordState: TextFieldState,
    oldPasswordError: String?,
    newPasswordError: String?,
    onSubmit: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        val keyboardState = keyboardAsState()
        AppSecureTextField(
            requestFocus = true,
            textFieldState = oldPasswordState,
            labelText = stringResource(SharedRes.strings.old_password.resourceId),
            placeholderText = stringResource(SharedRes.strings.enter_old_password.resourceId),
            isError = oldPasswordError != null,
            errorText = oldPasswordError,
            modifier = Modifier.fillMaxWidth(),
            imeAction = ImeAction.Next,
            onSubmit = { },
            keyboardState = keyboardState
        )
        AppSecureTextField(
            textFieldState = newPasswordState,
            labelText = stringResource(SharedRes.strings.new_password.resourceId),
            placeholderText = stringResource(SharedRes.strings.enter_new_password.resourceId),
            onSubmit = {
                focusManager.clearFocus()
                if (oldPasswordState.text.isNotBlank() && newPasswordState.text.isNotBlank()) {
                    onSubmit()
                }
            },
            isError = newPasswordError != null,
            errorText = newPasswordError,
            modifier = Modifier.fillMaxWidth(),
            // Constant: switching Send/Done per keystroke restarts the IME session and
            // the keyboard visibly flaps. Incomplete input is a no-op in onSubmit.
            imeAction = ImeAction.Send,
            keyboardState = keyboardState
        )
    }
}
