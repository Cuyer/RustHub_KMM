package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
import pl.cuyer.rusthub.ui.ads.iosBannerAdUnitId
import pl.cuyer.rusthub.ui.ads.IosAdsBridge
import pl.cuyer.rusthub.ui.ads.AdSlotChrome
import pl.cuyer.rusthub.ui.ads.RemoveAdsColumnWidth
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.ads.RemoveAdsOfferDialog

/**
 * iOS half of the anchored banner slot. Same eligibility gate, remove-ads
 * chrome and rewarded offer as Android; the creative itself is a classic GMA
 * banner built by the Swift host through [IosAdsBridge].
 */
@Composable
actual fun GlobalBottomBannerAdSlot() {
    val factory = IosAdsBridge.bannerViewFactory ?: return
    val heightFor = IosAdsBridge.bannerHeight ?: return

    val adViewModel = koinViewModel<AdPlacementViewModel>(key = AdPlacement.BANNER.name) {
        parametersOf(AdPlacement.BANNER)
    }
    val adState by adViewModel.state.collectAsStateWithLifecycle()
    if (adState.showRemoveAdsOffer) {
        RemoveAdsOfferDialog(
            onAction = adViewModel::onAction,
            isFindingAd = adState.isFindingAd,
        )
    }
    if (!adState.showAds) return

    // In a short window the control takes a fixed column beside the creative,
    // so the creative is sized to what is left; see AdSlotChrome.
    val isShortWindow = rememberIsShortWindow()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val creativeWidth = if (isShortWindow) maxWidth - RemoveAdsColumnWidth else maxWidth
        val widthPt = creativeWidth.value.toDouble()
        val heightPt = heightFor(widthPt)
        if (heightPt <= 0.0) return@BoxWithConstraints

        // Mirrors BannerAdCard on Android, which renders nothing until it holds
        // a real BannerAd. A GMA BannerView that never filled draws nothing at
        // all, so reserving its height regardless is precisely what put a blank
        // rectangle above the bottom bar — and iOS no-fills went unnoticed,
        // because the host registered no delegate and never retried, so one
        // failed request emptied the slot for the whole session, silently.
        //
        // Latches on the first fill and never clears. GMA keeps the current
        // creative up when an auto-refresh fails, so treating a later failure
        // as "hide the slot" would unmount a banner still showing a paid
        // impression — the same reason BannerAdCard keeps whatever is on screen
        // rather than blanking it.
        var hasAd by remember(widthPt) { mutableStateOf(false) }

        // Built once per width and retained across the mount, so the load that
        // is already in flight is the one that ends up on screen. Creating it
        // inside UIKitView's factory instead would restart the request every
        // time the subtree mounted.
        val bannerView = remember(widthPt) {
            factory(iosBannerAdUnitId, widthPt) { loaded -> if (loaded) hasAd = true }
        }

        if (!hasAd) return@BoxWithConstraints

        AdSlotChrome(
            isShortWindow = isShortWindow,
            onRemoveAdsClick = { adViewModel.onAction(AdAction.RequestRemoveAds) },
        ) {
            UIKitView(
                factory = { bannerView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightPt.dp),
            )
        }
    }
}
