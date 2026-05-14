package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.model.ads.AdsEntitlementState
import kotlin.time.Duration.Companion.milliseconds

private const val TAG = "ads_diag_entitlement"

class AdsEntitlementCoordinator(
    private val clearAllNativeAds: () -> Unit,
    private val adSuppressionStorage: AdSuppressionStorage,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(AdsEntitlementState())
    val state: StateFlow<AdsEntitlementState> = _state.asStateFlow()

    private var suppressionJob: Job? = null

    init {
        restorePersistedSuppression()
    }

    /**
     * On startup, check if a suppression window was persisted from a previous session.
     * If the expiry is still in the future, restore the in-memory state and start the
     * auto-expiry timer for the remaining duration.
     */
    private fun restorePersistedSuppression() {
        scope.launch {
            val expiresAt = adSuppressionStorage.getExpiresAt()
            val now = currentTimeMs()
            if (expiresAt > now) {
                val remaining = expiresAt - now
                Napier.d(
                    tag = TAG,
                    message = "restorePersistedSuppression: remainingMs=$remaining, expiresAt=$expiresAt",
                )
                _state.update { current ->
                    current.copy(isTemporarilySuppressed = true, suppressionExpiresAt = expiresAt)
                }
                scheduleAutoExpiry(remaining)
            } else if (expiresAt != 0L) {
                // Expired while the app was closed — clear the stale persisted value.
                Napier.d(tag = TAG, message = "restorePersistedSuppression: suppression expired, clearing")
                adSuppressionStorage.setExpiresAt(0L)
            }
        }
    }

    fun markUnknown() {
        Napier.d(tag = TAG, message = "markUnknown()")
        _state.update { AdsEntitlementState() }
    }

    fun markResolved(isSubscribed: Boolean) {
        Napier.d(tag = TAG, message = "markResolved(isSubscribed=$isSubscribed)")
        val shouldClearNativeAds = isSubscribed && !_state.value.isSubscribed
        _state.update { current ->
            AdsEntitlementState(
                isResolved = true,
                isSubscribed = isSubscribed,
                // preserve suppression unless the user just subscribed
                isTemporarilySuppressed = if (isSubscribed) false else current.isTemporarilySuppressed,
                suppressionExpiresAt = if (isSubscribed) 0L else current.suppressionExpiresAt,
            )
        }
        if (shouldClearNativeAds) {
            suppressionJob?.cancel()
            clearAllNativeAds()
            // Clear persisted suppression when user subscribes.
            scope.launch { adSuppressionStorage.setExpiresAt(0L) }
        }
    }

    /**
     * Grants a temporary ad-free window lasting [durationMs] milliseconds.
     * Existing native ads are cleared immediately. The suppression auto-expires
     * when the timer elapses; calling this again before expiry replaces the
     * active timer. The expiry timestamp is persisted to DataStore so it
     * survives app restarts.
     */
    fun grantTemporarySuppression(durationMs: Long) {
        val expiresAt = currentTimeMs() + durationMs
        Napier.d(tag = TAG, message = "grantTemporarySuppression: durationMs=$durationMs, expiresAt=$expiresAt")
        _state.update { current ->
            current.copy(isTemporarilySuppressed = true, suppressionExpiresAt = expiresAt)
        }
        clearAllNativeAds()
        scope.launch { adSuppressionStorage.setExpiresAt(expiresAt) }
        scheduleAutoExpiry(durationMs)
    }

    /** Clears suppression immediately (e.g. on user request or logout). */
    fun clearSuppression() {
        Napier.d(tag = TAG, message = "clearSuppression()")
        suppressionJob?.cancel()
        _state.update { current ->
            current.copy(isTemporarilySuppressed = false, suppressionExpiresAt = 0L)
        }
        scope.launch { adSuppressionStorage.setExpiresAt(0L) }
    }

    private fun scheduleAutoExpiry(durationMs: Long) {
        suppressionJob?.cancel()
        suppressionJob = scope.launch {
            delay(durationMs.milliseconds)
            clearSuppression()
        }
    }

    private fun currentTimeMs(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
