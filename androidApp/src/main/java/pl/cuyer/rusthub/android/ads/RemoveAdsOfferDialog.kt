package pl.cuyer.rusthub.android.ads

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.presentation.features.ads.AdAction

/**
 * Shown when the user taps the X button on a native ad card.
 * Offers to remove all ads for 24 hours in exchange for watching a rewarded ad.
 *
 * @param isAdReady Whether a rewarded ad is preloaded and ready to show immediately.
 * @param onAction Delegates [AdAction.WatchRewardedAd] and [AdAction.DismissRemoveAdsOffer] back
 *                 to the [NativeAdPlacementViewModel].
 */
@Composable
fun RemoveAdsOfferDialog(
    isAdReady: Boolean,
    onAction: (AdAction) -> Unit,
) {
    val activity = LocalActivity.current
    AlertDialog(
        onDismissRequest = { onAction(AdAction.DismissRemoveAdsOffer) },
        icon = {
            Icon(
                imageVector = Icons.Default.SmartDisplay,
                contentDescription = null,
            )
        },
        title = {
            Text(text = stringResource(SharedRes.strings.remove_ads_dialog_title.resourceId))
        },
        text = {
            Text(text = stringResource(SharedRes.strings.remove_ads_dialog_body.resourceId))
        },
        confirmButton = {
            Button(
                enabled = isAdReady,
                onClick = {
                    activity?.let { onAction(AdAction.WatchRewardedAd(it)) }
                },
            ) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_confirm.resourceId))
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(AdAction.DismissRemoveAdsOffer) }) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_cancel.resourceId))
            }
        },
    )
}
