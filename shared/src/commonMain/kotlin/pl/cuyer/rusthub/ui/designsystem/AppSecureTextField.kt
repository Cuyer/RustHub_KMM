package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.hide_password
import pl.cuyer.rusthub.show_or_hide_password
import pl.cuyer.rusthub.show_password
import pl.cuyer.rusthub.ui.util.keyboardAsState

@Composable
fun AppSecureTextField(
    modifier: Modifier = Modifier,
    textFieldState: TextFieldState,
    labelText: String,
    placeholderText: String,
    onSubmit: () -> Unit,
    imeAction: ImeAction,
    isError: Boolean = false,
    errorText: String? = null,
    /**
     * Autofill hint. Use [ContentType.Password] for sign-in and
     * [ContentType.NewPassword] where a password is being set, so the password
     * manager offers to save rather than only to fill.
     */
    contentType: ContentType? = null,
    requestFocus: Boolean = false,
    keyboardState: State<Boolean>? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    var passwordVisible by remember { mutableStateOf(false) }
    val resolvedKeyboardState = keyboardState ?: keyboardAsState()
    val isKeyboardOpen by resolvedKeyboardState
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { if (requestFocus) FocusRequester() else null }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(isKeyboardOpen) {
        if (!isKeyboardOpen) {
            focusManager.clearFocus()
        }
    }

    LaunchedEffect(lifecycleOwner.lifecycle) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            focusRequester?.requestFocus()
        }
    }

    val keyboardActionHandler =
        KeyboardActionHandler { performDefaultAction ->
            when (imeAction) {
                ImeAction.Next -> {
                    focusManager.moveFocus(FocusDirection.Down)
                }

                ImeAction.Done -> {
                    focusManager.clearFocus()
                }

                ImeAction.Search,
                ImeAction.Send -> {
                    focusManager.clearFocus()
                    onSubmit()
                }

                else -> {
                    performDefaultAction()
                }
            }
        }

    // `isError` alone paints the field red and says nothing.
    val semanticsModifier = Modifier.semantics {
        if (isError && errorText != null) error(errorText)
        if (contentType != null) this.contentType = contentType
    }

    OutlinedSecureTextField(
        textObfuscationMode = if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        modifier = (if (requestFocus) modifier.focusRequester(focusRequester!!) else modifier)
            .then(semanticsModifier),
        state = textFieldState,
        // Was omitted entirely, so the field advertised no imeAction to the IME
        // and the keyboard showed a plain return key while the handler below
        // waited for Next/Done/Send.
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
        ),
        label = {
            Text(
                text = labelText
            )
        },
        placeholder = {
            Text(
                text = placeholderText
            )
        },
        trailingIcon = {
            Crossfade(targetState = textFieldState.text.isNotEmpty()) { hasText ->
                if (hasText) {
                    IconButton(
                        onClick = { passwordVisible = !passwordVisible },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Crossfade(
                            targetState = passwordVisible,
                            label = stringResource(SharedRes.strings.show_or_hide_password)
                        ) { isVisible ->
                            Icon(
                                imageVector = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (isVisible) {
                                    stringResource(SharedRes.strings.hide_password)
                                } else {
                                    stringResource(SharedRes.strings.show_password)
                                }
                            )
                        }
                    }
                }
            }
        },
        isError = isError,
        interactionSource = interactionSource,
        supportingText = if (isError && errorText != null) {
            {
                Text(
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    text = errorText,
                )
            }
        } else null,
        onKeyboardAction = keyboardActionHandler
    )
}
