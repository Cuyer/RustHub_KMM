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
import pl.cuyer.rusthub.ui.ads.IosAdsBridge
import kotlin.concurrent.Volatile

private const val TAG = "AdsSessionCoordinator"

/**
 * iOS eligibility coordinator. The UMP + GMA SDKs live in the Swift host, so
 * every transition goes through [IosAdsBridge]; this class just owns the
 * state machine the shared [pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel]
 * consumes. `activity` parameters are ignored — the host presents from the
 * key window's root view controller.
 */
actual class AdsSessionCoordinator : KoinComponent {
    private val getProStatusUseCase: GetProStatusUseCase
        get() = get()

    // The ATT/UMP prompts are presented from the key window's root view
    // controller, so the host bridge has to be called on the main thread.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /**
     * Latched once the backend says this account is subscribed. Mirrors the
     * Android actual: a subscriber must never be shown the consent form and
     * must never have the ad SDK started, and [refreshStatus] can otherwise
     * revive eligibility from a consent stored while the account was free.
     */
    @Volatile
    private var isSubscriber = false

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
        scope.launch {
            // Checked before the form or the SDK starts. Fails open on
            // ProStatus.UNKNOWN (no account row) — that is the signed-out
            // state, where consent still has to be gathered.
            if (getProStatusUseCase().first() == ProStatus.PRO) {
                isSubscriber = true
                Napier.d(tag = TAG) { "[$source] subscriber; skipping consent" }
                publishSubscriberState()
                return@launch
            }
            val gather = IosAdsBridge.gatherConsent
            if (gather == null) {
                Napier.d(tag = TAG) { "[$source] no host consent bridge; ads stay off" }
                _state.update { it.copy(isInitialized = true) }
                return@launch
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

    actual fun refreshStatus(source: String) {
        if (isSubscriber) {
            publishSubscriberState()
            return
        }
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
