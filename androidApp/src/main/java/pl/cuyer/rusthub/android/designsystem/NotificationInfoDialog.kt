package pl.cuyer.rusthub.android.designsystem

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.SharedRes

@Composable
fun NotificationInfoDialog(
    showDialog: Boolean,
    title: Int = SharedRes.strings.enable_notifications.resourceId,
    message: Int = SharedRes.strings.stay_up_to_date_with_updates_and_news.resourceId,
    confirmButtonText: Int = SharedRes.strings.continue_further.resourceId,
    dismissButtonText: Int = SharedRes.strings.cancel.resourceId,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (showDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(text = stringResource(title)) },
            text = { Text(text = stringResource(message)) },
            confirmButton = {
                AppButton(onClick = onConfirm) {
                    Text(stringResource(confirmButtonText))
                }
            },
            dismissButton = {
                AppTextButton(onClick = onDismiss) {
                    Text(stringResource(dismissButtonText))
                }
            }
        )
    }
}
