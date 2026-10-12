package pl.cuyer.rusthub.ui.feature.settings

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
import androidx.compose.ui.platform.LocalFocusManager
import pl.cuyer.rusthub.ui.util.painterResource
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.delete
import pl.cuyer.rusthub.delete_account
import pl.cuyer.rusthub.delete_account_anonymous_warning
import pl.cuyer.rusthub.delete_account_subscription_warning
import pl.cuyer.rusthub.deleting_your_account_is_irreversible_all_your_data_will_be_removed
import pl.cuyer.rusthub.enter_your_password
import pl.cuyer.rusthub.ic_bin
import pl.cuyer.rusthub.manage_subscription
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.password
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppSecureTextField
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.keyboardAsState
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.requiresPasswordToDelete
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountAction
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.util.StoreNavigator
import org.koin.compose.koinInject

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
            if (currentState.provider?.requiresPasswordToDelete != true) true
            else passState.text.isNotBlank()
        }
    }

    if (currentState.showSubscriptionDialog) {
        val storeNavigator = koinInject<StoreNavigator>()
        AlertDialog(
            onDismissRequest = { onAction(DeleteAccountAction.OnDismissDialog) },
            title = { Text(text = stringResource(SharedRes.strings.delete_account)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
                    Text(
                        text = stringResource(
                            SharedRes.strings.delete_account_subscription_warning
                        )
                    )
                    if (currentState.hasAutoRenewingPlan) {
                        // Deleting the account does cancel auto-renew server-side,
                        // but the store page is where the user can see and manage
                        // the charge themselves. Routed through StoreNavigator
                        // rather than a Play URL: this is commonMain, and on iOS a
                        // hard-coded play.google.com link sent a subscriber to a
                        // page they cannot act on - they would delete the account
                        // while Apple kept billing them.
                        AppTextButton(
                            onClick = {
                                storeNavigator.openSubscriptionManagement(
                                    SubscriptionPlan.SUBSCRIPTION_ID
                                )
                            }
                        ) {
                            Text(
                                stringResource(
                                    SharedRes.strings.manage_subscription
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
                    Text(stringResource(SharedRes.strings.delete))
                }
            },
            dismissButton = {
                AppTextButton(onClick = { onAction(DeleteAccountAction.OnDismissDialog) }) {
                    Text(stringResource(SharedRes.strings.cancel))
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
                        text = stringResource(SharedRes.strings.delete_account),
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
                                SharedRes.strings.navigate_up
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
                DeleteAccountIntro(provider = currentState.provider)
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
                            Text(stringResource(SharedRes.strings.delete_account))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteAccountIntro(provider: AuthProvider?) {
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
                        painter = painterResource(SharedRes.images.ic_bin),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                Text(
                    text = stringResource(
                        SharedRes.strings
                            .deleting_your_account_is_irreversible_all_your_data_will_be_removed
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                // The generic warning covers "irreversible". What a guest additionally
                // needs to know is that there is no credential to come back with -
                // this account cannot be recovered by signing in again.
                if (provider?.isAnonymous == true) {
                    Text(
                        text = stringResource(
                            SharedRes.strings.delete_account_anonymous_warning
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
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
        if (provider?.requiresPasswordToDelete == true) {
            AppSecureTextField(
                textFieldState = passwordState,
                labelText = stringResource(SharedRes.strings.password),
                placeholderText = stringResource(SharedRes.strings.enter_your_password),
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
