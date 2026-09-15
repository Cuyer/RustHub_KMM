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
        val justSubscribed = isSubscribed && !_state.value.isSubscribed
        _state.update { current ->
            AdsEntitlementState(
                isResolved = true,
                isSubscribed = isSubscribed,
                // preserve suppression unless the user just subscribed
                isTemporarilySuppressed = if (isSubscribed) false else current.isTemporarilySuppressed,
                suppressionExpiresAt = if (isSubscribed) 0L else current.suppressionExpiresAt,
            )
        }
        if (justSubscribed) {
            suppressionJob?.cancel()
            // Clear persisted suppression when user subscribes.
            scope.launch { adSuppressionStorage.setExpiresAt(0L) }
        }
    }

    /**
     * Grants a temporary ad-free window lasting [durationMs] milliseconds, or
     * keeps the running one when that ends later: a grant only ever extends.
     * A grant used to replace the running window outright, so an ad-free user
     * who reached the 2 h grace grant from a "remove ads" offer lost what was
     * left of a 24 h one. The suppression auto-expires when the timer elapses,
     * and the expiry timestamp is persisted so it survives app restarts.
     */
    fun grantTemporarySuppression(durationMs: Long) {
        val expiresAt = currentTimeMs() + durationMs
        val active = _state.value
        if (active.isTemporarilySuppressed && active.suppressionExpiresAt >= expiresAt) {
            Napier.d(
                tag = TAG,
                message = "grantTemporarySuppression: keeping expiresAt=" +
                    "${active.suppressionExpiresAt}, later than $expiresAt",
            )
            return
        }
        Napier.d(tag = TAG, message = "grantTemporarySuppression: durationMs=$durationMs, expiresAt=$expiresAt")
        applySuppression(expiresAt)
        scope.launch {
            // markUnknown() clears the window in memory but not in storage, so
            // the stored expiry gets the same never-shorten comparison.
            val storedExpiresAt = adSuppressionStorage.getExpiresAt()
            if (storedExpiresAt > expiresAt) {
                applySuppression(storedExpiresAt)
            } else {
                adSuppressionStorage.setExpiresAt(expiresAt)
            }
        }
    }

    private fun applySuppression(expiresAt: Long) {
        _state.update { current ->
            current.copy(isTemporarilySuppressed = true, suppressionExpiresAt = expiresAt)
        }
        scheduleAutoExpiry(expiresAt - currentTimeMs())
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
