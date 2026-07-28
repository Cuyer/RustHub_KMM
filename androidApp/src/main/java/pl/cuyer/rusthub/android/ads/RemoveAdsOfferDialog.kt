package pl.cuyer.rusthub.android.ads

import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppTextButton
import pl.cuyer.rusthub.presentation.features.ads.AdAction

/**
 * Shown when the user taps the X button on a banner ad.
 * Offers to remove all ads for 24 hours in exchange for watching a rewarded ad.
 *
 * @param isAdReady Whether a rewarded ad is preloaded and ready to show immediately.
 * @param onAction Delegates [AdAction.WatchRewardedAd] and [AdAction.DismissRemoveAdsOffer] back
 *                 to the AdPlacementViewModel.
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
            AppFilledButton(
                enabled = isAdReady,
                onClick = {
                    activity?.let { onAction(AdAction.WatchRewardedAd(it)) }
                },
            ) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_confirm.resourceId))
            }
        },
        dismissButton = {
            AppTextButton(onClick = { onAction(AdAction.DismissRemoveAdsOffer) }) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_cancel.resourceId))
            }
        },
    )
}
