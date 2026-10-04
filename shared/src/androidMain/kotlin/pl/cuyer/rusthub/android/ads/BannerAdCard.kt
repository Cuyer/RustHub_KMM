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
import pl.cuyer.rusthub.util.BannerAdSlotManager
import pl.cuyer.rusthub.util.logAdPaid

/**
 * How often the slot asks again after a request came back empty, before its
 * first fill only: 4, 8, 16 and 32 s, then not until the app comes back to the
 * front. The iOS banner's ladder (AdsBridge.swift): a banner that cannot fill
 * usually cannot fill for a while, and hammering the request is wasted battery
 * and an invalid-traffic risk. After the first fill every request is the SDK's
 * own refresh.
 */
private const val MAX_LOAD_RETRIES = 4
private const val FIRST_LOAD_RETRY_MS = 4_000L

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
 * The slot requests its creative through [BannerAdSlotManager] and stays empty
 * (no placeholder, no shimmer) until one has loaded. After that the SDK
 * refreshes it in place, at the rate set on the ad unit in the AdMob UI and
 * only while it is on screen; the app runs no rotation of its own. Width is
 * measured from the slot so the adaptive size matches the request. A creative
 * the slot already showed before Settings took the tab shell down goes back up
 * instead of a new one; a recreated Activity asks for its own.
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
        val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        // The slot is the placement at any size: a rotation changes the adaptive
        // size, and with it the request, but not the slot.
        val slotId = placement.analyticsName

        val slots = koinInject<BannerAdSlotManager>()
        val analytics = koinInject<AppAnalytics>()
        var adView by remember(slotId, adUnitId, adSize.width, adSize.height) {
            mutableStateOf<AdView?>(null)
        }
        val activity = LocalActivity.current

        val lifecycleOwner = LocalLifecycleOwner.current
        LaunchedEffect(slotId, adUnitId, adSize.width, adSize.height, lifecycleOwner, activity) {
            val host = activity ?: return@LaunchedEffect
            // Only while the app is in front: nothing is requested for a slot
            // nobody can see.
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                var retries = 0
                while (true) {
                    // What the slot already holds goes back up rather than a new
                    // creative: when the tab shell comes back from Settings, or
                    // a fill that landed while the app was in the background.
                    slots.currentView(slotId, adSize, host)?.let { held ->
                        if (held !== adView) adView = held
                    }
                    // One request per slot, size and Activity; refreshing the
                    // creative is the SDK's job from then on.
                    if (slots.holds(slotId, adSize, host)) break
                    if (slots.load(slotId, adUnitId, adSize, host) != null) continue
                    if (retries == MAX_LOAD_RETRIES) break
                    delay(FIRST_LOAD_RETRY_MS shl retries)
                    retries++
                }
            }
        }

        val current = adView
        val currentAd: BannerAd? = current?.getBannerAd()
        if (current != null && currentAd != null) {
            // A creative carried over from the other orientation can be taller
            // than this slot's own size; it keeps its height until one of the
            // slot's own size replaces it rather than being cut. The creative
            // centres itself in width.
            val creativeHeight = maxOf(adSize.height, currentAd.getAdSize().height).dp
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
                            // The slot manager owns the view and settles it on
                            // release: a replaced creative goes with its view,
                            // the slot's current one is kept for the
                            // composition that puts the slot back (see
                            // BannerAdSlotManager.release).
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(creativeHeight),
                                factory = {
                                    // Revenue is reported per impression through
                                    // onAdPaid and nowhere else on this SDK; set
                                    // before the view is attached so no
                                    // impression fires without a listener.
                                    currentAd.adEventCallback = object : BannerAdEventCallback {
                                        override fun onAdPaid(value: AdValue) {
                                            analytics.logAdPaid(
                                                ad = currentAd,
                                                responseInfo = currentAd.getResponseInfo(),
                                                adFormat = AnalyticsEvent.AD_FORMAT_BANNER,
                                                value = value,
                                            )
                                        }
                                    }
                                    slots.host(slotId, current)
                                },
                                onRelease = { released ->
                                    slots.release(slotId, released)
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

