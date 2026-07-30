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
 * Offers to remove all ads temporarily in exchange for watching an ad.
 *
 * The CTA is always enabled: confirming runs the remove-ads chain, which
 * falls back across ad formats and grants the ad-free window outright when
 * no ad can be delivered through no fault of the user.
 *
 * @param onAction Delegates [AdAction.WatchRewardedAd] and [AdAction.DismissRemoveAdsOffer] back
 *                 to the AdPlacementViewModel.
 */
@Composable
fun RemoveAdsOfferDialog(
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
