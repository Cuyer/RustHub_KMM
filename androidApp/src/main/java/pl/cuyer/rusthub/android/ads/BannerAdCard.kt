package pl.cuyer.rusthub.android.ads

import android.util.Log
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer

private const val TAG = "banner_ads"

/**
 * Adaptive anchored banner ad, used for inline slots inside feeds (server /
 * item / monument lists).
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
fun BannerAdCard(
    adUnitId: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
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
                                            Log.d(TAG, "Banner loaded")
                                        }

                                        override fun onAdFailedToLoad(error: LoadAdError) {
                                            Log.w(TAG, "Banner failed to load: $error")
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

/**
 * Fixed 300×250 medium-rectangle (MREC) banner used on detail screens. Shows a
 * shimmer placeholder of the reserved size until the creative loads, and an
 * optional dismiss (X) button that surfaces the rewarded "remove ads" offer.
 *
 * If [adUnitId] is blank this composable emits nothing.
 */
@Composable
fun SquareBannerAdCard(
    adUnitId: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = MaterialTheme.shapes.medium,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    /** Called when the user taps the close/X button. Null hides the button. */
    onDismissClick: (() -> Unit)? = null,
) {
    if (adUnitId.isBlank()) return

    val adSize = remember { AdSize.MEDIUM_RECTANGLE }
    var bannerLoaded by remember(adUnitId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        shadowElevation = shadowElevation,
        tonalElevation = tonalElevation,
        shape = shape,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Reserve the MREC footprint and center the creative within it.
            Box(
                modifier = Modifier
                    .size(width = adSize.width.dp, height = adSize.height.dp),
                contentAlignment = Alignment.Center,
            ) {
                key(adUnitId) {
                    AndroidView(
                        modifier = Modifier
                            .size(width = adSize.width.dp, height = adSize.height.dp),
                        factory = { ctx ->
                            AdView(ctx).also { adView ->
                                adView.loadAd(
                                    BannerAdRequest.Builder(adUnitId, adSize).build(),
                                    object : AdLoadCallback<BannerAd> {
                                        override fun onAdLoaded(ad: BannerAd) {
                                            scope.launch {
                                                withContext(Dispatchers.Main.immediate) {
                                                    bannerLoaded = true
                                                }
                                            }
                                            Log.d(TAG, "Square banner loaded")
                                        }

                                        override fun onAdFailedToLoad(error: LoadAdError) {
                                            Log.w(TAG, "Square banner failed to load: $error")
                                        }
                                    },
                                )
                            }
                        },
                        onRelease = { adView -> adView.destroy() },
                    )
                }

                if (!bannerLoaded) {
                    Box(
                        modifier = Modifier
                            .size(width = adSize.width.dp, height = adSize.height.dp)
                            .shimmer(),
                    )
                }
            }

            if (onDismissClick != null) {
                IconButton(
                    onClick = onDismissClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(24.dp),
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
