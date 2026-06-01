package pl.cuyer.rusthub.android.ads

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.util.BannerAdPreloadManager

/** How often to re-check the preload buffer until a ready ad appears. */
private const val POLL_INTERVAL_MS = 500L

/**
 * Adaptive anchored banner ad. Used for the single banner anchored above the
 * bottom navigation bar.
 *
 * The creative is served exclusively from the [BannerAdPreloadManager] cache —
 * there is no on-demand fallback load. The slot stays empty (no placeholder,
 * no shimmer) until the preloader has a ready ad, then renders it instantly.
 * Width is measured from the slot so the adaptive size matches what was
 * preloaded.
 *
 * If the placement has no banner ad unit configured this composable emits
 * nothing, so callers don't need to guard against missing IDs.
 *
 * @param onDismissClick When non-null, shows a small close (X) button over the
 *                       ad that surfaces the rewarded "remove ads" offer.
 */
@Composable
fun BannerAdCard(
    placement: AdPlacement,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    onDismissClick: (() -> Unit)? = null,
) {
    val adUnitId = placement.bannerAdUnitId()
    if (adUnitId.isBlank()) return

    val context = LocalContext.current

    // BoxWithConstraints supplies the actual rendered width in dp, which is
    // required by the adaptive banner size API.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(1)
        val adSize = remember(widthDp) {
            AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        }
        val preloadId = remember(placement, adSize) {
            "${placement.analyticsName}-${adSize.width}x${adSize.height}"
        }

        val preloader = koinInject<BannerAdPreloadManager>()
        var ad by remember(preloadId, adUnitId) { mutableStateOf<BannerAd?>(null) }
        val activity = LocalActivity.current

        LaunchedEffect(preloadId, adUnitId, adSize) {
            preloader.ensureStarted(preloadId, adUnitId, adSize)
            // Poll the preload buffer until an ad is ready; the SDK refills it in
            // the background. No on-demand load, so the slot never double-requests.
            while (ad == null) {
                ad = preloader.pollAd(preloadId)
                if (ad == null) delay(POLL_INTERVAL_MS)
            }
        }

        val current = ad
        if (current != null && activity != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = containerColor,
                shadowElevation = shadowElevation,
                tonalElevation = tonalElevation,
                shape = shape,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(adSize.height.dp),
                ) {
                    key(current) {
                        // registerBannerAd attaches the preloaded ad to the AdView,
                        // which then owns it — destroying the AdView on release is
                        // the full cleanup (same ownership model as loadAd).
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(adSize.height.dp),
                            factory = { ctx ->
                                AdView(ctx).also { it.registerBannerAd(current, activity) }
                            },
                            onRelease = { adView -> adView.destroy() },
                        )
                    }

                    if (onDismissClick != null) {
                        IconButton(
                            onClick = onDismissClick,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(
                                    SharedRes.strings.remove_ads_for_duration_button.resourceId,
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
