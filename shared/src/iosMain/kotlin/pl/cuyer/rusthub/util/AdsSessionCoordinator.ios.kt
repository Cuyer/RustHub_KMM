package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState
import pl.cuyer.rusthub.ui.ads.IosAdsBridge

private const val TAG = "AdsSessionCoordinator"

/**
 * iOS eligibility coordinator. The UMP + GMA SDKs live in the Swift host, so
 * every transition goes through [IosAdsBridge]; this class just owns the
 * state machine the shared [pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel]
 * consumes. `activity` parameters are ignored — the host presents from the
 * key window's root view controller.
 */
actual class AdsSessionCoordinator {
    private val _state = MutableStateFlow(
        AdsEligibilityState(
            isInitialized = false,
            canRequestAds = false,
            isPrivacyOptionsRequired = false,
            isSdkReady = false,
        ),
    )
    actual val state: StateFlow<AdsEligibilityState> = _state.asStateFlow()

    actual fun gatherConsent(activity: Any, source: String) {
        val gather = IosAdsBridge.gatherConsent
        if (gather == null) {
            Napier.d(tag = TAG) { "[$source] no host consent bridge; ads stay off" }
            _state.update { it.copy(isInitialized = true) }
            return
        }
        gather { canRequestAds, privacyRequired, error ->
            if (error != null) Napier.w(tag = TAG) { "[$source] UMP error: $error" }
            _state.update {
                it.copy(
                    isInitialized = true,
                    canRequestAds = canRequestAds,
                    isPrivacyOptionsRequired = privacyRequired,
                    isSdkReady = IosAdsBridge.isSdkStarted,
                )
            }
        }
    }

    actual fun refreshStatus(source: String) {
        val status = IosAdsBridge.consentStatus ?: return
        _state.update {
            it.copy(
                canRequestAds = status(),
                isSdkReady = IosAdsBridge.isSdkStarted,
            )
        }
    }

    actual fun showPrivacyOptionsForm(
        activity: Any,
        source: String,
        onDismiss: (String?) -> Unit,
    ) {
        val show = IosAdsBridge.showPrivacyOptions
        if (show == null) {
            onDismiss(null)
            return
        }
        show { error ->
            refreshStatus(source)
            onDismiss(error)
        }
    }
}
