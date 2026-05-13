package pl.cuyer.rusthub.android.ads

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.android.designsystem.shimmer

/**
 * Adaptive banner ad shown as a fallback when a native ad fails to load.
 *
 * Uses [AdSize.getLargeAnchoredAdaptiveBannerAdSize] to calculate the optimal
 * height for the available width, then delegates loading to [AdView.loadAd]
 * with an [AdLoadCallback]. The [AdView] is the rendered surface itself — no
 * separate view extraction is required.
 *
 * A [key] block tied to [adUnitId] + computed [AdSize] ensures the [AdView]
 * is recreated (and the old one destroyed via [AndroidView.onRelease]) only
 * when those parameters genuinely change (e.g. screen rotation causes a
 * different width bucket).
 *
 * If [adUnitId] is blank this composable emits nothing, so callers don't need
 * to guard against missing IDs.
 */
@Composable
fun BannerAdFallbackCard(
    adUnitId: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 8.dp,
    tonalElevation: Dp = 2.dp,
) {
    if (adUnitId.isBlank()) return

    val context = LocalContext.current

    // BoxWithConstraints supplies the actual rendered width in dp, which is
    // required by the adaptive banner size API.
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(1)
        val adSize = remember(widthDp) {
            AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        }

        // Resets to false whenever the ad unit or size bucket changes so the
        // shimmer is shown again while the new request is in-flight.
        var bannerLoaded by remember(adUnitId, widthDp) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = containerColor,
            shadowElevation = shadowElevation,
            tonalElevation = tonalElevation,
            shape = shape,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // key() forces AndroidView to be fully recreated — triggering onRelease
                // on the old AdView — whenever the ad unit ID or computed size changes.
                key(adUnitId, adSize) {
                    AndroidView(
                        // Explicit height instead of wrapContentHeight: AdView reports
                        // 0 during Compose measurement, collapsing the LazyColumn slot
                        // and letting subsequent items fill the gap. Using the known
                        // AdSize height reserves the correct space from the first frame.
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(adSize.height.dp),
                        factory = { ctx ->
                            AdView(ctx).also { adView ->
                                adView.loadAd(
                                    BannerAdRequest.Builder(adUnitId, adSize).build(),
                                    object : AdLoadCallback<BannerAd> {
                                        override fun onAdLoaded(ad: BannerAd) {
                                            // GMA SDK fires callbacks on a background thread.
                                            // mutableStateOf writes must happen on the main
                                            // thread, so post back before touching Compose state.
                                            scope.launch {
                                                withContext(Dispatchers.Main.immediate) {
                                                    bannerLoaded = true
                                                }
                                            }
                                            Log.d(TAG, "Banner fallback loaded")
                                        }

                                        override fun onAdFailedToLoad(error: LoadAdError) {
                                            Log.w(TAG, "Banner fallback failed to load: $error")
                                        }
                                    },
                                )
                            }
                        },
                        onRelease = { adView -> adView.destroy() },
                    )
                }

                // Shimmer covers the reserved slot height while the AdView is
                // fetching. Once onAdLoaded fires (bannerLoaded = true) it
                // disappears and the rendered banner shows through.
                if (!bannerLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(adSize.height.dp)
                            .shimmer(),
                    )
                }
            }
        }
    }
}

private const val TAG = "banner_ads"
