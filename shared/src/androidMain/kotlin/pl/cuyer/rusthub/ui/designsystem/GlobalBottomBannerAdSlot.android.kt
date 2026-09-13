package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.android.ads.BannerAdCard
import pl.cuyer.rusthub.ui.ads.RemoveAdsOfferDialog
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel

@Composable
actual fun GlobalBottomBannerAdSlot() {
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
    if (adState.showAds) {
        BannerAdCard(
            placement = AdPlacement.BANNER,
            modifier = Modifier.fillMaxWidth(),
            onDismissClick = { adViewModel.onAction(AdAction.RequestRemoveAds) },
        )
    }
}
