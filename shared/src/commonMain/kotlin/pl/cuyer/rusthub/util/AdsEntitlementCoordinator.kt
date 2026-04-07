package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.cuyer.rusthub.domain.model.ads.AdsEntitlementState

class AdsEntitlementCoordinator {
    private val _state = MutableStateFlow(AdsEntitlementState())
    val state: StateFlow<AdsEntitlementState> = _state.asStateFlow()

    fun markUnknown() {
        _state.value = AdsEntitlementState()
    }

    fun markResolved(isSubscribed: Boolean) {
        _state.value = AdsEntitlementState(
            isResolved = true,
            isSubscribed = isSubscribed,
        )
    }
}

