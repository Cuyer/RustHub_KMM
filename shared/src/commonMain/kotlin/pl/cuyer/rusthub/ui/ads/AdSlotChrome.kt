package pl.cuyer.rusthub.ui.ads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.remove_ads_button

/**
 * Width the "Remove ads" control keeps beside the creative in a short window.
 * Wide enough for the longest of the eight translations of the label on one
 * line, with its own gutters; the banner gets the rest of the row.
 */
val RemoveAdsColumnWidth: Dp = 128.dp

/** Space between the control and the creative, in either arrangement. */
val AdSlotGutter: Dp = 8.dp

/**
 * Frames the banner creative with its one control.
 *
 * Above the creative in a normal window, beside it in a short one: on a phone
 * on its side every vertical dp is content the reader came for, and the row
 * has width to spare. Either way the control never sits on the creative and
 * an 8 dp gutter separates the two, so the touch area of the control (grown to
 * 48 dp) ends where the creative begins.
 *
 * There is deliberately no "Ad" label of our own any more: the network draws
 * its own attribution on every creative, and the row that carried ours cost
 * 52 dp on every screen for a word the creative already said.
 */
@Composable
fun AdSlotChrome(
    isShortWindow: Boolean,
    onRemoveAdsClick: () -> Unit,
    modifier: Modifier = Modifier,
    creative: @Composable () -> Unit,
) {
    if (isShortWindow) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(RemoveAdsColumnWidth),
                contentAlignment = Alignment.Center,
            ) {
                RemoveAdsPill(onClick = onRemoveAdsClick)
            }
            Box(modifier = Modifier.weight(1f)) {
                creative()
            }
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AdSlotGutter),
                horizontalArrangement = Arrangement.End,
            ) {
                RemoveAdsPill(onClick = onRemoveAdsClick)
            }
            Spacer(modifier = Modifier.height(AdSlotGutter))
            creative()
        }
    }
}

/**
 * The compact "Remove ads" control: a tonal pill that opens the rewarded
 * offer. Visibly 32 dp, touchable at 48 dp; the extra touch height is what the
 * gutter around it is sized for.
 */
@Composable
private fun RemoveAdsPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = stringResource(SharedRes.strings.remove_ads_button),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
