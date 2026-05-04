package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

private const val TAG = "ads_diag_session"

actual class AdsSessionCoordinator : KoinComponent {
    private val adsConsentManager: AdsConsentManager
        get() = get()
    private val monetizationAnalytics: MonetizationAnalytics
        get() = get()
    private val adsSdkInitializer: AdsSdkInitializer
        get() = get()

    private val _state = MutableStateFlow(AdsEligibilityState())
    actual val state: StateFlow<AdsEligibilityState> = _state.asStateFlow()

    actual fun gatherConsent(activity: Any, source: String) {
        // Benchmark builds skip UMP entirely so the cold-start CUJ is
        // deterministic and the onboarding CTA is reachable on the first
        // frame. The flag is only true for the `benchmark` build type
        // (see androidApp/build.gradle.kts and EnvironmentConfig).
        if (AndroidEnvironmentConfigHolder.requireConfig().skipUmpForBenchmark) {
            Napier.d(tag = TAG, message = "[$source] gatherConsent SKIPPED (benchmark)")
            updateState(isInitialized = true, source = source)
            return
        }
        Napier.d(tag = TAG, message = "[$source] gatherConsent START")
        val t0 = System.currentTimeMillis()
        adsConsentManager.gatherConsent(activity) {
            Napier.d(tag = TAG, message = "[$source] gatherConsent DONE in ${System.currentTimeMillis() - t0}ms")
            updateState(isInitialized = true, source = source)
        }
    }

    actual fun refreshStatus(source: String) {
        Napier.d(tag = TAG, message = "[$source] refreshStatus")
        updateState(isInitialized = state.value.isInitialized, source = source)
    }

    actual fun showPrivacyOptionsForm(
        activity: Any,
        source: String,
        onDismiss: (String?) -> Unit,
    ) {
        adsConsentManager.showPrivacyOptionsForm(activity) { error ->
            updateState(isInitialized = true, source = source)
            onDismiss(error)
        }
    }

    private fun updateState(
        isInitialized: Boolean,
        source: String,
    ) {
        publishState(isInitialized = isInitialized)
        val updated = state.value
        Napier.d(
            tag = TAG,
            message = "[$source] updateState: canRequestAds=${updated.canRequestAds}, " +
                "isSdkReady=${updated.isSdkReady}, isInitialized=${updated.isInitialized}",
        )

        // Start SDK initialization lazily only after consent says ads may be
        // requested. This avoids eagerly booting third-party ad/mediation code
        // during application startup while still keeping ad readiness reactive.
        if (updated.canRequestAds && !updated.isSdkReady) {
            adsSdkInitializer.ensureInitialized()
            adsSdkInitializer.onReady {
                Napier.d(tag = TAG, message = "[$source] adsSdkInitializer.onReady callback fired")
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
        val isSdkReady = canRequestAds && adsSdkInitializer.isInitialized
        Napier.d(
            tag = TAG,
            message = "publishState: isInitialized=$isInitialized, canRequestAds=$canRequestAds, " +
                "isSdkReady=$isSdkReady, sdkInitialized=${adsSdkInitializer.isInitialized}",
        )
        _state.update {
            AdsEligibilityState(
                isInitialized = isInitialized,
                canRequestAds = canRequestAds,
                isPrivacyOptionsRequired = adsConsentManager.isPrivacyOptionsRequired,
                isSdkReady = isSdkReady,
            )
        }
    }
}
