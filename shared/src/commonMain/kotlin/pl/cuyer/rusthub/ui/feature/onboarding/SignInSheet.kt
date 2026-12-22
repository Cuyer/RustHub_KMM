package pl.cuyer.rusthub.ui.feature.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.drop
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.continue_further
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.e_mail
import pl.cuyer.rusthub.enter_your_e_mail
import pl.cuyer.rusthub.onboarding_enter
import pl.cuyer.rusthub.onboarding_sign_in_new
import pl.cuyer.rusthub.onboarding_sign_in_title
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingAction
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingState
import pl.cuyer.rusthub.presentation.features.onboarding.SignInSheet
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.designsystem.AppTextField
import pl.cuyer.rusthub.ui.designsystem.AuthProviderButton
import pl.cuyer.rusthub.ui.designsystem.OrDivider
import pl.cuyer.rusthub.ui.feature.auth.OtherPlatformAccountText
import pl.cuyer.rusthub.ui.feature.auth.continueText
import pl.cuyer.rusthub.ui.feature.auth.otherPlatformAccountTitle
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.exposeTestTagsAsResourceIds
import pl.cuyer.rusthub.use_another_email
import pl.cuyer.rusthub.verifying_device

/** Everything for someone who has an account: the providers this platform offers, or an e-mail. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SignInSheet(
    state: State<OnboardingState>,
    onAction: (OnboardingAction) -> Unit,
) {
    val target = state.value.signInSheet
    // What the sheet still shows while it slides away.
    var shown by remember { mutableStateOf<SignInSheet?>(null) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    LaunchedEffect(target) {
        if (target != null) {
            val isClosing = shown != null
            shown = target
            // A sheet that has just been composed opens by itself.
            if (isClosing) sheetState.show()
        } else if (shown != null) {
            try {
                sheetState.hide()
            } catch (_: CancellationException) {
                // A finger on the sheet stops the slide; the sheet goes either way.
                ensureActive()
            }
            shown = null
        }
    }
    val content = shown ?: return
    ModalBottomSheet(
        onDismissRequest = { onAction(OnboardingAction.OnCloseSignInSheet) },
        sheetState = sheetState,
    ) {
        val focusManager = LocalFocusManager.current
        Column(
            modifier = Modifier
                // The sheet is a window of its own, so the screen's setting does not reach it.
                .exposeTestTagsAsResourceIds()
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { focusManager.clearFocus() })
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.medium)
                .padding(bottom = 24.dp),
        ) {
            when (content) {
                SignInSheet.Methods -> SignInMethods(state = state.value, onAction = onAction)
                is SignInSheet.OtherPlatformAccount -> OtherPlatformAccount(
                    account = content,
                    onAction = onAction,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineSmallEmphasized,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SignInMethods(state: OnboardingState, onAction: (OnboardingAction) -> Unit) {
    val focusManager = LocalFocusManager.current
    val isIdle = state.signingInWith == null
    SheetTitle(
        text = stringResource(SharedRes.strings.onboarding_sign_in_title),
        modifier = Modifier.padding(bottom = spacing.medium),
    )
    SignInError(error = state.error, modifier = Modifier.padding(bottom = spacing.xmedium))
    if (state.availableSocialAuthProviders.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.xxmedium)) {
            state.availableSocialAuthProviders.forEach { provider ->
                AuthProviderButton(
                    provider = provider,
                    text = provider.continueText(),
                    enabled = isIdle || state.signingInWith == provider,
                    isLoading = state.signingInWith == provider,
                ) {
                    focusManager.clearFocus()
                    onAction(OnboardingAction.OnSocialLogin(provider))
                }
            }
            OrDivider()
        }
    }
    EmailRow(
        email = state.email,
        error = state.emailError,
        isEnabled = isIdle,
        isLoading = state.signingInWith == AuthProvider.LOCAL,
        onAction = onAction,
    )
    // One line, so the sheet does not grow while the player waits.
    Crossfade(
        targetState = state.isVerifyingDevice,
        modifier = Modifier.padding(top = spacing.xxmedium),
        label = "sign-in-note",
    ) { isVerifying ->
        Text(
            text = stringResource(
                if (isVerifying) {
                    SharedRes.strings.verifying_device
                } else {
                    SharedRes.strings.onboarding_sign_in_new
                },
            ),
            modifier = if (isVerifying) {
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            } else {
                Modifier
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EmailRow(
    email: String,
    error: String?,
    isEnabled: Boolean,
    isLoading: Boolean,
    onAction: (OnboardingAction) -> Unit,
) {
    // The field owns what is typed and the state follows it. Writing the state back into the
    // field dropped characters typed faster than the round trip.
    val field = rememberTextFieldState(email)
    val currentAction by rememberUpdatedState(onAction)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }
            .drop(1)
            .collect { currentAction(OnboardingAction.OnEmailChange(it)) }
    }
    val focusManager = LocalFocusManager.current
    Row(
        modifier = Modifier.padding(top = spacing.xsmall),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
    ) {
        AppTextField(
            modifier = Modifier
                .weight(1f)
                .testTag(TestTags.ONBOARDING_EMAIL_FIELD),
            textFieldState = field,
            labelText = stringResource(SharedRes.strings.e_mail),
            placeholderText = stringResource(SharedRes.strings.enter_your_e_mail),
            keyboardType = KeyboardType.Email,
            // Constant: swapping the action restarts the keyboard's session, and it blinks.
            imeAction = ImeAction.Send,
            readOnly = !isEnabled,
            onSubmit = { onAction(OnboardingAction.OnContinueWithEmail) },
            isError = error != null,
            errorText = error,
            contentType = ContentType.EmailAddress,
        )
        val next = stringResource(SharedRes.strings.continue_further)
        FilledIconButton(
            onClick = {
                focusManager.clearFocus()
                onAction(OnboardingAction.OnContinueWithEmail)
            },
            shapes = IconButtonDefaults.shapes(
                shape = MaterialTheme.shapes.extraSmall,
                pressedShape = MaterialTheme.shapes.extraLarge,
            ),
            modifier = Modifier
                // The outline starts under the half of the label that stands above it.
                .padding(
                    top = with(LocalDensity.current) {
                        MaterialTheme.typography.bodySmall.lineHeight.toDp() / 2
                    },
                )
                .size(56.dp)
                .testTag(TestTags.ONBOARDING_CONTINUE_EMAIL)
                .semantics { contentDescription = next },
            enabled = isEnabled,
            colors = if (isLoading) {
                IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.primary,
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                IconButtonDefaults.filledIconButtonColors()
            },
        ) {
            if (isLoading) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = LocalContentColor.current,
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OtherPlatformAccount(
    account: SignInSheet.OtherPlatformAccount,
    onAction: (OnboardingAction) -> Unit,
) {
    otherPlatformAccountTitle(account.provider)?.let { SheetTitle(it) }
    OtherPlatformAccountText(
        provider = account.provider,
        email = account.email,
        modifier = Modifier.padding(top = spacing.xsmall, bottom = 20.dp),
    )
    AppFilledButton(
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        onClick = { onAction(OnboardingAction.OnUseAnotherEmail) },
    ) {
        Text(
            text = stringResource(SharedRes.strings.use_another_email),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
    AppTextButton(
        modifier = Modifier.fillMaxWidth().padding(top = spacing.xsmall),
        onClick = { onAction(OnboardingAction.OnContinueAsGuest) },
    ) {
        Text(
            text = stringResource(SharedRes.strings.onboarding_enter),
            style = MaterialTheme.typography.titleMediumEmphasized,
        )
    }
}
