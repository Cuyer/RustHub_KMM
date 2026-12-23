package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.clear
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.util.keyboardAsState

@Composable
fun AppTextField(
    modifier: Modifier = Modifier,
    textFieldState: TextFieldState,
    labelText: String,
    placeholderText: String,
    keyboardType: KeyboardType,
    /** Gene strings are upper-case, so their field asks for a caps keyboard. */
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    suffix: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    imeAction: ImeAction,
    requestFocus: Boolean = false,
    readOnly: Boolean = false,
    onSubmit: () -> Unit = { },
    isError: Boolean = false,
    errorText: String? = null,
    /**
     * Autofill hint. Without one, Credential Manager, Google Autofill and iCloud
     * Keychain never offer to fill *or save* — every sign-in was hand-typed.
     */
    contentType: ContentType? = null,
    /** Hint under the field. An error message takes its place while one is set. */
    supportingText: String? = null,
    maxLength: Int? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    showCharacterCounter: Boolean = false,
    keyboardState: State<Boolean>? = null
) {

    val interactionSource = remember {
        MutableInteractionSource()
    }
    val resolvedKeyboardState = keyboardState ?: keyboardAsState()
    val isKeyboardOpen by resolvedKeyboardState
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusRequester = remember { if (requestFocus) FocusRequester() else null }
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

                ImeAction.Search -> {
                    focusManager.clearFocus()
                    onSubmit()
                }

                ImeAction.Send -> {
                    focusManager.clearFocus()
                    onSubmit()
                }

                else -> {
                    performDefaultAction()
                }
            }
        }

    // `isError` alone paints the field red and says nothing: a failed submit was
    // completely silent to a screen reader, and these screens clear focus on
    // submit so the user is not even parked on the offending field.
    val semanticsModifier = Modifier.semantics {
        if (isError && errorText != null) error(errorText)
        if (contentType != null) this.contentType = contentType
    }

    // Compose on iOS lays an empty line out from the system font and adds the style's leading to
    // it, so an empty field stood 3 dp taller than a filled one. One line needs no line height.
    val textStyle = LocalTextStyle.current.let { style ->
        if (lineLimits == TextFieldLineLimits.SingleLine) {
            style.copy(lineHeight = TextUnit.Unspecified)
        } else {
            style
        }
    }

    OutlinedTextField(
        modifier = (if (requestFocus) modifier.focusRequester(focusRequester!!) else modifier)
            .then(semanticsModifier),
        state = textFieldState,
        textStyle = textStyle,
        lineLimits = lineLimits,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        onKeyboardAction = keyboardActionHandler,
        label = {
            Text(text = labelText)
        },
        placeholder = {
            Text(text = placeholderText)
        },
        trailingIcon = trailingIcon ?: {
            // `text` is a CharSequence; the old `.toString().isNotEmpty()`
            // allocated a full copy of the field's contents on every keystroke.
            if (!readOnly && textFieldState.text.isNotEmpty()) {
                IconButton(
                    onClick = { textFieldState.setTextAndPlaceCursorAtEnd("") }
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(SharedRes.strings.clear)
                    )
                }
            }
        },
        readOnly = readOnly,
        interactionSource = interactionSource,
        inputTransformation = maxLength?.let { InputTransformation.maxLengthReject(it) },
        suffix = suffix,
        isError = isError,
        supportingText = when {
            isError && errorText != null -> {
                {
                    // Polite live region so the message is spoken when it
                    // appears, rather than only if focus happens to return here.
                    Text(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        text = errorText,
                    )
                }
            }

            showCharacterCounter && maxLength != null -> {
                {
                    Text(
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                        text = "${textFieldState.text.length}/$maxLength"
                    )
                }
            }

            supportingText != null -> {
                { Text(supportingText) }
            }

            else -> null
        }
    )
}

@Composable
private fun AppTextFieldPreview() {
    RustHubTheme {
        Column(modifier = Modifier.fillMaxSize()) {
            val state = rememberTextFieldState()
            AppTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                textFieldState = state,
                labelText = "E-mail",
                placeholderText = "Wpisz swój email",
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                requestFocus = false
            )
        }
    }
}
