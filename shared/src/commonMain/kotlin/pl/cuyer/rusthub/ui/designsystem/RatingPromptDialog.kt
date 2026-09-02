package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.StarRate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.presentation.review.ReviewPromptChoice

/**
 * Asks whether the user wants to rate the app, replacing the store-hosted
 * in-app review sheet. Android only in practice: App Store Review Guideline
 * 5.6.1 disallows custom review prompts, so on iOS the coordinator asks
 * through StoreKit ([pl.cuyer.rusthub.util.StoreReviewRequester]) and never
 * emits the event this dialog is shown for.
 *
 * Deliberately two buttons, not three. The dismiss button is a permanent opt
 * out, so anyone who does not want to be asked can end it in one tap; a soft
 * "maybe later" is still reachable by dismissing the dialog the usual ways
 * (back press, tapping outside), which [ReviewPromptChoice.LATER] covers.
 * Squeezing a third action into the dialog's flow row overflows in the longer
 * locales for no benefit.
 *
 * The dialog never asks how much the user likes the app before deciding who to
 * send to the store — that is review gating, and both stores forbid it.
 */
@Composable
fun RatingPromptDialog(onChoice: (ReviewPromptChoice) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoice(ReviewPromptChoice.LATER) },
        icon = {
            Icon(
                imageVector = Icons.Default.StarRate,
                contentDescription = null,
            )
        },
        title = {
            Text(text = stringResource(SharedRes.strings.rate_app_dialog_title))
        },
        text = {
            Text(text = stringResource(SharedRes.strings.rate_app_dialog_body))
        },
        confirmButton = {
            AppFilledButton(onClick = { onChoice(ReviewPromptChoice.RATE) }) {
                Text(text = stringResource(SharedRes.strings.rate_app_dialog_confirm))
            }
        },
        dismissButton = {
            AppTextButton(onClick = { onChoice(ReviewPromptChoice.NEVER) }) {
                Text(text = stringResource(SharedRes.strings.rate_app_dialog_dismiss))
            }
        },
    )
}
