package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import kotlin.concurrent.Volatile

private const val TAG = "ads_diag_session"

actual class AdsSessionCoordinator : KoinComponent {
    private val adsConsentManager: AdsConsentManager
        get() = get()
    private val adsSdkInitializer: AdsSdkInitializer
        get() = get()
    private val getProStatusUseCase: GetProStatusUseCase
        get() = get()

    // Main.immediate: the UMP entry points must be called from the main thread
    // with an Activity, and the caller already posts this off the critical
    // frame. `immediate` keeps an already-on-main call inline, so nothing that
    // used to run synchronously gains a frame of latency.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /**
     * Latched once the backend says this account is subscribed.
     *
     * A subscriber must never see the UMP form and must never boot the GMA
     * SDK: they paid for an ad-free app, and consenting to personalised ads
     * they will never be shown is a privacy cost with no upside. The latch is
     * needed as well as the check in [gatherConsent] because [refreshStatus]
     * can reach [updateState] on its own — a user who was free yesterday still
     * has a stored UMP consent, so `canRequestAds` is true and would otherwise
     * initialise the ad SDK behind their back.
     */
    @Volatile
    private var isSubscriber = false

    private val _state = MutableStateFlow(AdsEligibilityState())
    actual val state: StateFlow<AdsEligibilityState> = _state.asStateFlow()

    actual fun gatherConsent(activity: Any, source: String) {
        scope.launch {
            // Resolved before the form or the SDK starts, from the backend
            // flag on the local user row — which is in the database already,
            // so this costs a query rather than a round trip.
            if (resolveIsSubscriber()) {
                Napier.d(tag = TAG, message = "[$source] subscriber; skipping consent")
                publishSubscriberState()
                return@launch
            }
            Napier.d(tag = TAG, message = "[$source] gatherConsent START")
            val t0 = System.currentTimeMillis()
            adsConsentManager.gatherConsent(activity) {
                val elapsed = System.currentTimeMillis() - t0
                Napier.d(tag = TAG, message = "[$source] gatherConsent DONE in ${elapsed}ms")
                updateState(isInitialized = true, source = source)
            }
        }
    }

    actual fun refreshStatus(source: String) {
        Napier.d(tag = TAG, message = "[$source] refreshStatus")
        if (isSubscriber) {
            publishSubscriberState()
            return
        }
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

    /**
     * Fails **open** on [ProStatus.UNKNOWN] — i.e. no account row — because
     * that is the signed-out state, where consent still has to be gathered
     * before anything can be shown.
     */
    private suspend fun resolveIsSubscriber(): Boolean {
        val subscribed = getProStatusUseCase().first() == ProStatus.PRO
        if (subscribed) isSubscriber = true
        return subscribed
    }

    /** Resolved, with ads off for good: nothing waits on an answer that never comes. */
    private fun publishSubscriberState() {
        _state.update {
            AdsEligibilityState(
                isInitialized = true,
                canRequestAds = false,
                isPrivacyOptionsRequired = false,
                isSdkReady = false,
            )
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
        // Never for a subscriber: stored consent from a free past would
        // otherwise be enough to boot the SDK for someone who bought ad-free.
        if (updated.canRequestAds && !updated.isSdkReady && !isSubscriber) {
            adsSdkInitializer.ensureInitialized()
            adsSdkInitializer.onReady {
                Napier.d(tag = TAG, message = "[$source] adsSdkInitializer.onReady callback fired")
                publishState(isInitialized = true)
            }
        }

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
