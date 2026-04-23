package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState

actual class AdsSessionCoordinator {
    private val _state = MutableStateFlow(
        AdsEligibilityState(
            isInitialized = true,
            canRequestAds = false,
            isPrivacyOptionsRequired = false,
            isSdkReady = false,
        ),
    )
    actual val state: StateFlow<AdsEligibilityState> = _state.asStateFlow()

    actual fun gatherConsent(activity: Any, source: String) = Unit
    actual fun refreshStatus(source: String) = Unit

    actual fun showPrivacyOptionsForm(
        activity: Any,
        source: String,
        onDismiss: (String?) -> Unit,
    ) {
        onDismiss(null)
    }
}
