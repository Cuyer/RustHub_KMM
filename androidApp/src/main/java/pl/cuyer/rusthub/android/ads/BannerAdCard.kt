package pl.cuyer.rusthub.android.ads

import android.util.Log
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
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.shimmer
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.util.BannerAdPreloadManager

private const val TAG = "banner_ads"

/**
 * Adaptive anchored banner ad, used for inline slots inside feeds (server /
 * item / monument lists).
 *
 * Renders an ad pulled from the [BannerAdPreloadManager] cache when one is
 * ready (zero load latency), and otherwise loads one on demand so the slot is
 * never left empty on a cold cache. Width is measured from the slot so the
 * adaptive size matches what was preloaded.
 *
 * If the placement has no banner ad unit configured this composable emits
 * nothing, so callers don't need to guard against missing IDs.
 */
@Composable
fun BannerAdCard(
    placement: AdPlacement,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = MaterialTheme.shapes.small,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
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
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = containerColor,
            shadowElevation = shadowElevation,
            tonalElevation = tonalElevation,
            shape = shape,
        ) {
            PreloadAwareBanner(
                preloadId = preloadId,
                adUnitId = adUnitId,
                adSize = adSize,
                sizeModifier = Modifier
                    .fillMaxWidth()
                    .height(adSize.height.dp),
            )
        }
    }
}

/**
 * Fixed 300×250 medium-rectangle (MREC) banner used on detail screens. Same
 * preload-first behaviour as [BannerAdCard], plus an optional dismiss (X) button
 * that surfaces the rewarded "remove ads" offer.
 */
@Composable
fun SquareBannerAdCard(
    placement: AdPlacement,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    shape: Shape = MaterialTheme.shapes.medium,
    shadowElevation: Dp = 1.dp,
    tonalElevation: Dp = 0.dp,
    /** Called when the user taps the close/X button. Null hides the button. */
    onDismissClick: (() -> Unit)? = null,
) {
    val adUnitId = placement.bannerAdUnitId()
    if (adUnitId.isBlank()) return

    val adSize = remember { AdSize.MEDIUM_RECTANGLE }
    val preloadId = remember(placement) { "${placement.analyticsName}-mrec" }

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
            PreloadAwareBanner(
                preloadId = preloadId,
                adUnitId = adUnitId,
                adSize = adSize,
                sizeModifier = Modifier.size(width = adSize.width.dp, height = adSize.height.dp),
            )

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

/**
 * Shared rendering for both banner shapes:
 * 1. ensure the preloader is warming this [preloadId];
 * 2. poll one ready ad — render it instantly by registering it on an [AdView] if present;
 * 3. otherwise load one on demand (with a shimmer placeholder) while the
 *    preload cache fills for next time.
 */
@Composable
private fun PreloadAwareBanner(
    preloadId: String,
    adUnitId: String,
    adSize: AdSize,
    sizeModifier: Modifier,
) {
    val preloader = koinInject<BannerAdPreloadManager>()

    var preloadedAd by remember(preloadId, adUnitId) { mutableStateOf<BannerAd?>(null) }
    var polled by remember(preloadId, adUnitId) { mutableStateOf(false) }
    val activity = LocalActivity.current

    LaunchedEffect(preloadId, adUnitId, adSize) {
        preloader.ensureStarted(preloadId, adUnitId, adSize)
        preloadedAd = preloader.pollAd(preloadId)
        polled = true
    }

    Box(modifier = sizeModifier) {
        val ad = preloadedAd
        when {
            ad != null && activity != null -> {
                key(ad) {
                    // registerBannerAd attaches the preloaded ad to the AdView,
                    // which then owns it — destroying the AdView on release is
                    // the full cleanup (same ownership model as loadAd).
                    AndroidView(
                        modifier = sizeModifier,
                        factory = { ctx -> AdView(ctx).also { it.registerBannerAd(ad, activity) } },
                        onRelease = { adView -> adView.destroy() },
                    )
                }
            }

            polled -> FallbackBannerAd(adUnitId = adUnitId, adSize = adSize, sizeModifier = sizeModifier)

            else -> Box(modifier = sizeModifier.shimmer())
        }
    }
}

/**
 * On-demand banner load used when the preload cache has no ad ready. Mirrors the
 * adaptive/MREC sizing of its caller and shows a shimmer until the creative loads.
 */
@Composable
private fun FallbackBannerAd(
    adUnitId: String,
    adSize: AdSize,
    sizeModifier: Modifier,
) {
    var bannerLoaded by remember(adUnitId, adSize) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(modifier = sizeModifier) {
        key(adUnitId, adSize) {
            AndroidView(
                modifier = sizeModifier,
                factory = { ctx ->
                    AdView(ctx).also { adView ->
                        adView.loadAd(
                            BannerAdRequest.Builder(adUnitId, adSize).build(),
                            object : AdLoadCallback<BannerAd> {
                                override fun onAdLoaded(ad: BannerAd) {
                                    // GMA SDK fires callbacks off the main thread; hop back
                                    // before touching Compose state.
                                    scope.launch {
                                        withContext(Dispatchers.Main.immediate) {
                                            bannerLoaded = true
                                        }
                                    }
                                    Log.d(TAG, "Banner loaded on demand")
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

        if (!bannerLoaded) {
            Box(modifier = sizeModifier.shimmer())
        }
    }
}
