package pl.cuyer.rusthub.ui.ads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.remove_ads_dialog_body
import pl.cuyer.rusthub.remove_ads_dialog_cancel
import pl.cuyer.rusthub.remove_ads_dialog_confirm
import pl.cuyer.rusthub.remove_ads_dialog_title
import pl.cuyer.rusthub.remove_ads_finding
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
    isFindingAd: Boolean = false,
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
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = stringResource(SharedRes.strings.remove_ads_dialog_body))
                // The ad loads on demand, so the tap can take a few seconds:
                // say so, in the dialog the user is already looking at.
                if (isFindingAd) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(SharedRes.strings.remove_ads_finding),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppFilledButton(
                onClick = { onAction(AdAction.WatchRewardedAd(activity)) },
                enabled = !isFindingAd,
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
