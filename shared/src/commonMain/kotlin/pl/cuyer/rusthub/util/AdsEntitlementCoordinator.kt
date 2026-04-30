package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.ads.AdsEntitlementState
import pl.cuyer.rusthub.domain.usecase.ads.ClearAllNativeAdsUseCase

private const val TAG = "ads_diag_entitlement"

class AdsEntitlementCoordinator(
    private val clearAllNativeAdsUseCase: ClearAllNativeAdsUseCase,
) {
    private val _state = MutableStateFlow(AdsEntitlementState())
    val state: StateFlow<AdsEntitlementState> = _state.asStateFlow()

    fun markUnknown() {
        Napier.d(tag = TAG, message = "markUnknown()")
        _state.update { AdsEntitlementState() }
    }

    fun markResolved(isSubscribed: Boolean) {
        Napier.d(tag = TAG, message = "markResolved(isSubscribed=$isSubscribed)")
        val shouldClearNativeAds = isSubscribed && !_state.value.isSubscribed
        _state.update {
            AdsEntitlementState(
                isResolved = true,
                isSubscribed = isSubscribed,
            )
        }
        if (shouldClearNativeAds) {
            clearAllNativeAdsUseCase()
        }
    }
}
