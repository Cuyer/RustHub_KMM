package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
import pl.cuyer.rusthub.ui.ads.IOS_TEST_BANNER_AD_UNIT_ID
import pl.cuyer.rusthub.ui.ads.IosAdsBridge
import pl.cuyer.rusthub.ui.ads.RemoveAdsChromeBar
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
        RemoveAdsOfferDialog(onAction = adViewModel::onAction)
    }
    if (!adState.showAds) return

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val widthPt = maxWidth.value.toDouble()
        val heightPt = heightFor(widthPt)
        if (heightPt <= 0.0) return@BoxWithConstraints
        Column(modifier = Modifier.fillMaxWidth()) {
            RemoveAdsChromeBar(
                onDismissClick = { adViewModel.onAction(AdAction.RequestRemoveAds) },
            )
            UIKitView(
                factory = { factory(IOS_TEST_BANNER_AD_UNIT_ID, widthPt) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightPt.dp),
            )
        }
    }
}
