package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.ads.AdsEntitlementState

class AdsEntitlementCoordinator {
    private val _state = MutableStateFlow(AdsEntitlementState())
    val state: StateFlow<AdsEntitlementState> = _state.asStateFlow()

    fun markUnknown() {
        _state.update { AdsEntitlementState() }
    }

    fun markResolved(isSubscribed: Boolean) {
        _state.update {
            AdsEntitlementState(
                isResolved = true,
                isSubscribed = isSubscribed,
            )
        }
    }
}

