package pl.cuyer.rusthub.android.designsystem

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
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.util.composeUtil.keyboardAsState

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

    OutlinedTextField(
        modifier = if (requestFocus) modifier.focusRequester(focusRequester!!) else modifier,
        state = textFieldState,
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
            if (!readOnly && textFieldState.text.toString().isNotEmpty()) {
                IconButton(
                    onClick = { textFieldState.setTextAndPlaceCursorAtEnd("") }
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(SharedRes.strings.clear.resourceId)
                    )
                }
            }
        },
        readOnly = readOnly,
        interactionSource = interactionSource,
        inputTransformation = maxLength?.let { InputTransformation.maxLength(it) },
        suffix = suffix,
        isError = isError,
        supportingText = when {
            isError && errorText != null -> {
                { Text(errorText) }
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
@Preview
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
