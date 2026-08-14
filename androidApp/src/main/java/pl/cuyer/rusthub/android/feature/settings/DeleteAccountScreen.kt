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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppSecureTextField
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.android.theme.appTopAppBarColors
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.keyboardAsState
import pl.cuyer.rusthub.common.getImageByFileName
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isSocial
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountAction
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

private val DeleteAccountFormMaxWidth = 640.dp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeleteAccountScreen(
    onNavigateUp: () -> Unit,
    state: State<DeleteAccountState>,
    onAction: (DeleteAccountAction) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val currentState = state.value
    val passState = rememberSyncedTextFieldState(currentState.password)
    val latestAction = rememberUpdatedState(onAction)
    val onDelete = remember(focusManager, passState) {
        {
            focusManager.clearFocus()
            latestAction.value(DeleteAccountAction.OnPasswordChange(passState.text.toString()))
            latestAction.value(DeleteAccountAction.OnDelete)
        }
    }
    val buttonEnabled by remember(currentState.provider, passState) {
        derivedStateOf {
            if (currentState.provider?.isSocial == true) true else passState.text.isNotBlank()
        }
    }

    if (currentState.showSubscriptionDialog) {
        val uriHandler = LocalUriHandler.current
        val packageName = LocalContext.current.packageName
        AlertDialog(
            onDismissRequest = { onAction(DeleteAccountAction.OnDismissDialog) },
            title = { Text(text = stringResource(SharedRes.strings.delete_account.resourceId)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                    Text(
                        text = stringResource(
                            SharedRes.strings.delete_account_subscription_warning.resourceId
                        )
                    )
                    if (currentState.hasAutoRenewingPlan) {
                        // Deleting the account does cancel auto-renew server-side,
                        // but the Play page is where the user can see and manage
                        // the charge themselves.
                        AppTextButton(
                            onClick = {
                                uriHandler.openUri(
                                    "https://play.google.com/store/account/subscriptions" +
                                        "?sku=${SubscriptionPlan.SUBSCRIPTION_ID}" +
                                        "&package=$packageName"
                                )
                            }
                        ) {
                            Text(
                                stringResource(
                                    SharedRes.strings.manage_subscription_play.resourceId
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                AppFilledButton(
                    onClick = { onAction(DeleteAccountAction.OnConfirmDelete) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(SharedRes.strings.delete.resourceId))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { onAction(DeleteAccountAction.OnDismissDialog) }) {
                    Text(stringResource(SharedRes.strings.cancel.resourceId))
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = appTopAppBarColors(),
                title = {
                    Text(
                        text = stringResource(SharedRes.strings.delete_account.resourceId),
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
                // Keep background taps invisible to accessibility services.
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = DeleteAccountFormMaxWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(spacing.medium),
                verticalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                DeleteAccountIntro()
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(spacing.medium),
                    ) {
                        DeleteAccountFields(
                            provider = currentState.provider,
                            passwordState = passState,
                            passwordError = currentState.passwordError,
                            onDelete = onDelete,
                        )
                        AppFilledButton(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = buttonEnabled,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            isLoading = currentState.isLoading,
                            onClick = onDelete,
                        ) {
                            Text(stringResource(SharedRes.strings.delete_account.resourceId))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteAccountIntro() {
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
                color = MaterialTheme.colorScheme.errorContainer,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        modifier = Modifier.size(36.dp),
                        painter = painterResource(getImageByFileName("ic_bin").drawableResId),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Text(
                text = stringResource(
                    SharedRes.strings
                        .deleting_your_account_is_irreversible_all_your_data_will_be_removed
                        .resourceId
                ),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Composable
private fun DeleteAccountFields(
    provider: AuthProvider?,
    passwordState: TextFieldState,
    passwordError: String?,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        val keyboardState = keyboardAsState()
        if (provider?.isSocial != true) {
            AppSecureTextField(
                textFieldState = passwordState,
                labelText = stringResource(SharedRes.strings.password.resourceId),
                placeholderText = stringResource(SharedRes.strings.enter_your_password.resourceId),
                onSubmit = { if (passwordState.text.isNotBlank()) onDelete() },
                isError = passwordError != null,
                errorText = passwordError,
                modifier = Modifier.fillMaxWidth(),
                // Constant: switching Send/Done per keystroke restarts the IME session
                // and the keyboard visibly flaps. Blank input is a no-op in onSubmit.
                imeAction = ImeAction.Send,
                keyboardState = keyboardState
            )
        }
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
