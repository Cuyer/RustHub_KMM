package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cancel
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.electricity_delete
import pl.cuyer.rusthub.electricity_delete_body
import pl.cuyer.rusthub.electricity_delete_title
import pl.cuyer.rusthub.electricity_rename
import pl.cuyer.rusthub.electricity_start_time
import pl.cuyer.rusthub.ok
import pl.cuyer.rusthub.save
import pl.cuyer.rusthub.ui.designsystem.AppTextButton

/** The plan's name, prefilled; at most [ElectricityPlan.NAME_MAX_LENGTH] characters. */
@Composable
internal fun RenamePlanDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(name, selection = TextRange(0, name.length)))
    }
    val valid = ElectricityPlan.normalizeName(text.text) != null
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val confirm = {
        if (valid) {
            onRename(text.text)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(SharedRes.strings.electricity_rename)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    if (it.text.length <= ElectricityPlan.NAME_MAX_LENGTH) text = it
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                modifier = Modifier.focusRequester(focusRequester),
            )
        },
        confirmButton = {
            AppTextButton(onClick = confirm, enabled = valid) {
                Text(text = stringResource(SharedRes.strings.save))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                Text(text = stringResource(SharedRes.strings.cancel))
            }
        },
    )
}

/** Deleting cannot be undone, so it asks first, naming the plan. */
@Composable
internal fun DeletePlanDialog(name: String, onDelete: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(SharedRes.strings.electricity_delete_title, name)) },
        text = { Text(text = stringResource(SharedRes.strings.electricity_delete_body)) },
        confirmButton = {
            AppTextButton(
                onClick = {
                    onDismiss()
                    onDelete()
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_delete))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                Text(text = stringResource(SharedRes.strings.cancel))
            }
        },
    )
}

/** A 24-hour picker for the hour every run starts at. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartTimeDialog(startHour: Double, onPick: (Double) -> Unit, onDismiss: () -> Unit) {
    val (hours, minutes) = clockParts(startHour)
    val state = rememberTimePickerState(
        initialHour = hours,
        initialMinute = minutes,
        is24Hour = true,
    )
    TimePickerDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(SharedRes.strings.electricity_start_time)) },
        confirmButton = {
            AppTextButton(
                onClick = {
                    onPick(startHourOf(state.hour, state.minute))
                    onDismiss()
                },
            ) {
                Text(text = stringResource(SharedRes.strings.ok))
            }
        },
        dismissButton = {
            AppTextButton(onClick = onDismiss) {
                Text(text = stringResource(SharedRes.strings.cancel))
            }
        },
    ) {
        TimePicker(state = state)
    }
}
