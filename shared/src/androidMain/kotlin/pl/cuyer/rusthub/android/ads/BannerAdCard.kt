package pl.cuyer.rusthub.android.ads

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import pl.cuyer.rusthub.ui.ads.AdSlotChrome
import pl.cuyer.rusthub.ui.ads.RemoveAdsColumnWidth
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.BannerAdPreloadManager
import pl.cuyer.rusthub.util.logAdPaid

/** How often to re-check the preload buffer until the first ad appears. */
private const val POLL_INTERVAL_MS = 500L

/**
 * How long each creative stays on screen before the next one is pulled.
 *
 * Deliberately just above AdMob's 30-second floor rather than at its 60-second
 * default: ads are this app's primary revenue - the largest segment of the user
 * base cannot be billed through Play at all - so the goal is the most impressions
 * the policy allows. Refreshing faster than 30s is not counted and puts the
 * account at risk, so the one second of margin is the point. Do not lower it.
 */
private const val REFRESH_INTERVAL_MS = 31_000L

/**
 * Retry cadence once something is already on screen and the buffer runs dry.
 * Slower than the cold-start poll because there is nothing to fix urgently —
 * the current creative keeps showing.
 */
private const val REFILL_RETRY_MS = 5_000L

/**
 * Anchored adaptive banner ad. Used for the single banner anchored above the
 * bottom navigation bar (or, in a short window, at the bottom of the content
 * beside the navigation rail).
 *
 * The STANDARD anchored size, on purpose. The large variant this used to ask
 * for is documented by AdMob for non-scrolling layouts and may take a fifth of
 * the screen: on a 427 dp-wide phone it measured 133 dp, and with the control
 * row and the bar under it the ad slot was a third of every portrait screen.
 * Every RustHub screen scrolls. The current-orientation size caps at 90 dp and
 * comes back shorter still on a phone on its side.
 *
 * The creative is served exclusively from the [BannerAdPreloadManager] cache —
 * there is no on-demand fallback load. The slot stays empty (no placeholder,
 * no shimmer) until the preloader has a ready ad, then renders it instantly.
 * Width is measured from the slot so the adaptive size matches what was
 * preloaded. A creative the slot already showed - before an Activity
 * recreation, or before Settings took the tab shell down - goes back up
 * instead, and keeps its place in the rotation interval.
 *
 * If the placement has no banner ad unit configured this composable emits
 * nothing, so callers don't need to guard against missing IDs.
 *
 * @param onDismissClick When non-null, shows the "remove ads" control beside
 *                       or above the ad — never over the creative, per AdMob
 *                       banner policy — that surfaces the rewarded offer. See
 *                       [AdSlotChrome] for the arrangement.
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
    // required by the adaptive banner size API. In a short window the control
    // takes a fixed column beside the creative, so the creative is sized to
    // what is left.
    val isShortWindow = rememberIsShortWindow()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val creativeWidth = if (isShortWindow) maxWidth - RemoveAdsColumnWidth else maxWidth
        val widthDp = creativeWidth.value.toInt().coerceAtLeast(1)
        val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
        val preloadId = remember(placement, adSize) {
            "${placement.analyticsName}-${adSize.width}x${adSize.height}"
        }
        // The slot is the placement at any size: a rotation changes the adaptive
        // size, and with it the preload id, but not the slot or its interval.
        val slotId = placement.analyticsName

        val preloader = koinInject<BannerAdPreloadManager>()
        val analytics = koinInject<AppAnalytics>()
        var ad by remember(preloadId, adUnitId) { mutableStateOf<BannerAd?>(null) }
        val activity = LocalActivity.current

        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(preloadId, adUnitId, adSize, lifecycleOwner) {
            preloader.ensureStarted(preloadId, adUnitId, adSize)
            // What the slot already shows goes back up rather than a new
            // creative: after an Activity recreation, or when the tab shell
            // comes back from Settings.
            if (ad == null) ad = preloader.currentAd(slotId, adSize.width)
            // Only while the app is actually in front. This loop used to run
            // under a plain LaunchedEffect, which keeps running while the app is
            // backgrounded - rotating creatives nobody can see inflates
            // impressions against viewability and is an AdMob policy risk.
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // Preloaded ads are single-use: registerBannerAd attaches one
                // creative to the AdView and that is the whole of its life. The
                // console's refresh rate applies to loadAd(), not to this path,
                // so nothing here rotates on its own.
                //
                // The old loop exited the moment the first ad arrived and never
                // polled again. This slot is mounted in the persistent shell, so
                // it survives every tab switch - which meant exactly one banner
                // impression for an entire session, however long the session ran.
                while (true) {
                    // The interval runs from the swap, not from this block
                    // starting. It used to restart on every return to RESUMED
                    // (an interstitial, a permission dialog, the billing sheet,
                    // an app switch), so the creative was replaced the moment
                    // the user came back. Only what is left of it is waited
                    // out - by an empty slot after a rotation too - so no way
                    // back to the screen buys an early impression.
                    delay(preloader.remainingDisplayMs(slotId))
                    val next = preloader.pollAd(preloadId)
                    if (next != null) {
                        preloader.onAdShown(slotId, next, REFRESH_INTERVAL_MS)
                        ad = next
                    } else {
                        // Keep whatever is on screen rather than blanking the
                        // slot; the SDK refills the buffer in the background.
                        delay(if (ad == null) POLL_INTERVAL_MS else REFILL_RETRY_MS)
                    }
                }
            }
        }

        val current = ad
        if (current != null && activity != null) {
            // A creative carried over from the other orientation can be taller
            // than this slot's own size; it keeps its height until the next
            // swap rather than being cut. The creative centres itself in width.
            val creativeHeight = maxOf(adSize.height, current.getAdSize().height).dp
            val creative: @Composable () -> Unit = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.BANNER_AD),
                    color = containerColor,
                    shadowElevation = shadowElevation,
                    tonalElevation = tonalElevation,
                    shape = shape,
                    // A hairline in the outline role: the creative is whatever
                    // colour the network sends, and against the sand page its
                    // edge measured 1.17:1 in light and glared in dark.
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(creativeHeight),
                    ) {
                        key(current) {
                            // The preloader registers the ad with the AdView and
                            // settles it on release: a replaced creative is
                            // destroyed with its AdView, the slot's current one
                            // is kept for the composition that puts the slot
                            // back (see BannerAdPreloadManager.release).
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(creativeHeight),
                                factory = { ctx ->
                                    // Revenue is reported per impression through
                                    // onAdPaid and nowhere else on this SDK; set
                                    // before the ad is attached so no impression
                                    // fires without a listener.
                                    current.adEventCallback = object : BannerAdEventCallback {
                                        override fun onAdPaid(value: AdValue) {
                                            analytics.logAdPaid(
                                                ad = current,
                                                responseInfo = current.getResponseInfo(),
                                                adFormat = AnalyticsEvent.AD_FORMAT_BANNER,
                                                value = value,
                                            )
                                        }
                                    }
                                    AdView(ctx).also {
                                        preloader.attach(slotId, it, current, activity)
                                    }
                                },
                                onRelease = { adView ->
                                    preloader.release(slotId, adView, current)
                                },
                            )
                        }
                    }
                }
            }
            if (onDismissClick != null) {
                AdSlotChrome(
                    isShortWindow = isShortWindow,
                    onRemoveAdsClick = onDismissClick,
                    creative = creative,
                )
            } else {
                creative()
            }
        }
    }
}

