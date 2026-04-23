package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState

actual class AdsSessionCoordinator : KoinComponent {
    private val adsConsentManager: AdsConsentManager
        get() = get()
    private val monetizationAnalytics: MonetizationAnalytics
        get() = get()
    private val nextGenAdsInitializer: NextGenAdsInitializer
        get() = get()

    private val _state = MutableStateFlow(AdsEligibilityState())
    actual val state: StateFlow<AdsEligibilityState> = _state.asStateFlow()

    actual fun gatherConsent(activity: Any, source: String) {
        adsConsentManager.gatherConsent(activity) {
            updateState(isInitialized = true, source = source, activity = activity)
        }
    }

    actual fun refreshStatus(source: String) {
        updateState(isInitialized = state.value.isInitialized, source = source, activity = null)
    }

    actual fun showPrivacyOptionsForm(
        activity: Any,
        source: String,
        onDismiss: (String?) -> Unit,
    ) {
        adsConsentManager.showPrivacyOptionsForm(activity) { error ->
            updateState(isInitialized = true, source = source, activity = activity)
            onDismiss(error)
        }
    }

    private fun updateState(
        isInitialized: Boolean,
        source: String,
        activity: Any?,
    ) {
        publishState(isInitialized = isInitialized)
        val updated = state.value

        (activity as? android.app.Activity)
            ?.applicationContext
            ?.takeIf { updated.canRequestAds }
            ?.let { context ->
                nextGenAdsInitializer.initializeIfNeeded(context) {
                    publishState(isInitialized = true)
                }
            }

        monetizationAnalytics.logAdsConsentUpdated(
            source = source,
            canRequestAds = updated.canRequestAds,
            isPrivacyOptionsRequired = updated.isPrivacyOptionsRequired,
        )
    }

    private fun publishState(isInitialized: Boolean) {
        val canRequestAds = adsConsentManager.canRequestAds
        _state.update {
            AdsEligibilityState(
                isInitialized = isInitialized,
                canRequestAds = canRequestAds,
                isPrivacyOptionsRequired = adsConsentManager.isPrivacyOptionsRequired,
                isSdkReady = canRequestAds && nextGenAdsInitializer.isInitialized,
            )
        }
    }
}
