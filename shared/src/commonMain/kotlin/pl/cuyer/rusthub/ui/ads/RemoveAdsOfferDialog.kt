package pl.cuyer.rusthub.ui.ads

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppTextButton
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity

/**
 * Shown when the user taps "Remove ads" on a banner. Offers a temporary
 * ad-free window in exchange for watching a rewarded ad. Cross-platform: the
 * activity handle is the platform's — a real Activity on Android, an opaque
 * token on iOS where presentation goes through the host bridge.
 */
@Composable
fun RemoveAdsOfferDialog(
    onAction: (AdAction) -> Unit,
) {
    val activity = rememberPlatformActivity()
    AlertDialog(
        onDismissRequest = { onAction(AdAction.DismissRemoveAdsOffer) },
        icon = {
            Icon(
                imageVector = Icons.Default.SmartDisplay,
                contentDescription = null,
            )
        },
        title = { Text(text = stringResource(SharedRes.strings.remove_ads_dialog_title)) },
        text = { Text(text = stringResource(SharedRes.strings.remove_ads_dialog_body)) },
        confirmButton = {
            AppFilledButton(
                onClick = { onAction(AdAction.WatchRewardedAd(activity)) },
            ) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_confirm))
            }
        },
        dismissButton = {
            AppTextButton(onClick = { onAction(AdAction.DismissRemoveAdsOffer) }) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_cancel))
            }
        },
    )
}
