package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.coroutines.resume
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor() {

    actual suspend fun currentToken(budgetMs: Long, forceRefresh: Boolean): AppCheckTokenResult {
        if (!IosAppCheckBridge.isConfigured) {
            logAppCheckToken(
                message = "token_unavailable_bridge_not_configured",
                warn = true,
            )
            return AppCheckTokenResult.Failure(
                reason = AppCheckFailureReason.CONFIGURATION,
                detail = "bridge_not_configured",
            )
        }

        val totalMark = TimeSource.Monotonic.markNow()
        var currentDelay = INITIAL_DELAY_MS
        var lastFailure = AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.UNKNOWN,
            detail = "no_attempt_completed",
        )
        var attemptNumber = 0

        while (attemptNumber < MAX_ATTEMPTS) {
            attemptNumber++
            val remaining = budgetMs - totalMark.elapsedNow().inWholeMilliseconds
            if (remaining < MIN_ATTEMPT_BUDGET_MS) {
                logAppCheckToken(
                    message = "token_budget_exhausted attempt=$attemptNumber " +
                        "remainingMs=$remaining budgetMs=$budgetMs " +
                        "reason=${lastFailure.reason.code}",
                    warn = true,
                )
                break
            }

            val attemptMark = TimeSource.Monotonic.markNow()
            var throwable: Throwable? = null
            val outcome: AppCheckTokenResult = try {
                // Wrapped rather than awaited bare because the bridge can
                // legitimately hand back a null token, and `withTimeoutOrNull`
                // signals its own expiry with null too. Android disambiguates
                // by asking the SDK's `Task.isComplete`; there is no task here,
                // so the holder carries the distinction instead. A null holder
                // means our budget expired with the bridge's completion still
                // unfired — which is exactly what InFlight describes.
                val holder = withTimeoutOrNull(remaining) {
                    TokenHolder(requestToken(forceRefresh = forceRefresh || attemptNumber > 1))
                }
                when {
                    holder == null -> AppCheckTokenResult.InFlight
                    holder.token.isNullOrBlank() -> AppCheckTokenResult.Failure(
                        reason = AppCheckFailureReason.UNKNOWN,
                        detail = "blank_token",
                    )
                    else -> AppCheckTokenResult.Success(holder.token)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throwable = e
                classify(e)
            }

            val elapsedMillis = attemptMark.elapsedNow().inWholeMilliseconds
            val totalMillis = totalMark.elapsedNow().inWholeMilliseconds

            if (outcome is AppCheckTokenResult.Success) {
                logAppCheckToken(
                    message = "token_success attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis totalMs=$totalMillis budgetMs=$budgetMs",
                )
                return outcome
            }

            if (outcome is AppCheckTokenResult.InFlight) {
                logAppCheckToken(
                    message = "token_in_flight attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis totalMs=$totalMillis budgetMs=$budgetMs",
                )
                // The budget is gone by construction; nothing left to retry with.
                return outcome
            }

            val failure = outcome as AppCheckTokenResult.Failure
            lastFailure = failure

            val nextAttemptCost = currentDelay + MIN_ATTEMPT_BUDGET_MS
            val budgetAllowsRetry =
                totalMark.elapsedNow().inWholeMilliseconds + nextAttemptCost <= budgetMs
            val isLastAttempt = attemptNumber == MAX_ATTEMPTS
            if (!failure.reason.isTransient || isLastAttempt || !budgetAllowsRetry) {
                logAppCheckToken(
                    message = "token_failed attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis totalMs=$totalMillis budgetMs=$budgetMs " +
                        "reason=${failure.reason.code} detail=${failure.detail} " +
                        "budgetAllowedRetry=$budgetAllowsRetry",
                    warn = true,
                    throwable = throwable,
                )
                if (failure.reason == AppCheckFailureReason.UNKNOWN && throwable != null) {
                    CrashReporter.recordException(throwable)
                }
                return failure
            }

            logAppCheckToken(
                message = "token_retry attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                    "totalMs=$totalMillis delayMs=$currentDelay reason=${failure.reason.code}",
                warn = true,
                throwable = throwable,
            )
            delay(currentDelay)
            currentDelay *= 2
        }
        return lastFailure
    }

    /**
     * Fire-and-forget mint through the bridge.
     *
     * No wedge escape on this platform: the process-wide stuck-task problem is
     * a shape of `DefaultFirebaseAppCheck` on Android (one `cachedTokenTask`
     * handed to every caller and clearable by nothing public). `FIRAppCheck`
     * coalesces differently, and reaching `limitedUseToken(completion:)` would
     * need a second bridge entry point on the Swift side — worth adding only if
     * iOS is ever seen to wedge.
     */
    actual fun warm() {
        if (!IosAppCheckBridge.isConfigured) return
        IosAppCheckBridge.fetchToken(forceRefresh = false) { _, _ -> }
        logAppCheckToken("warm_started")
    }

    /**
     * The Swift bridge hands back an `NSError` flattened to its
     * `localizedDescription`, so there is no error domain or code left to
     * branch on. Attestation on iOS is DeviceCheck/App Attest talking to
     * `firebaseappcheck.googleapis.com`, and the failure that matters — the
     * endpoint being unreachable — is the one worth naming; everything else
     * stays [AppCheckFailureReason.UNKNOWN] rather than being guessed at.
     *
     * Widening this needs the bridge to carry the NSError domain and code
     * through first; see [IosAppCheckBridge].
     */
    private fun classify(error: Throwable): AppCheckTokenResult.Failure {
        val message = error.message.orEmpty()
        val reason = if (NETWORK_ERROR_MARKERS.any { message.contains(it, ignoreCase = true) }) {
            AppCheckFailureReason.ATTESTATION_UNREACHABLE
        } else {
            AppCheckFailureReason.UNKNOWN
        }
        return AppCheckTokenResult.Failure(
            reason = reason,
            detail = "ios:${message.take(MAX_DETAIL_LENGTH)}",
        )
    }

    private suspend fun requestToken(forceRefresh: Boolean): String? =
        suspendCancellableCoroutine { cont ->
            IosAppCheckBridge.fetchToken(forceRefresh) { token, error ->
                if (!cont.isActive) return@fetchToken
                if (error != null && token.isNullOrBlank()) {
                    cont.resumeWith(
                        Result.failure(AppCheckBridgeException(error))
                    )
                } else {
                    cont.resume(token)
                }
            }
        }

    private fun logAppCheckToken(
        message: String,
        warn: Boolean = false,
        throwable: Throwable? = null,
    ) {
        val fullMessage = "[app_check_diag] $message"
        if (warn) {
            Napier.w(tag = TAG, message = fullMessage, throwable = throwable)
        } else {
            Napier.d(tag = TAG, message = fullMessage)
        }
        CrashReporter.log(fullMessage)
    }

    /** Distinguishes "the bridge returned null" from "we stopped waiting". */
    private class TokenHolder(val token: String?)

    private companion object {
        private const val TAG = "app_check_diag"

        /**
         * Cap on attempts within one call. The budget is the real limit; this
         * only stops a pathological fast-failing chain from spinning.
         */
        private const val MAX_ATTEMPTS = 3
        private const val INITIAL_DELAY_MS = 1000L

        /**
         * Least remaining budget worth starting an attempt with. Below this an
         * attempt can only end in a timeout. Matches the Android actual so the
         * two platforms spend one budget the same way.
         */
        private const val MIN_ATTEMPT_BUDGET_MS = 1_500L

        /** Keeps a diagnostic detail loggable rather than a response dump. */
        private const val MAX_DETAIL_LENGTH = 200

        /**
         * Substrings of `NSURLErrorDomain` localized descriptions that mean the
         * attestation endpoint was not reachable. Matching on text is a
         * stopgap forced by the bridge's flattened error, not a preference.
         */
        private val NETWORK_ERROR_MARKERS = listOf(
            "offline",
            "network connection",
            "Could not connect",
            "hostname could not be found",
            "timed out",
        )
    }
}

private class AppCheckBridgeException(message: String) : RuntimeException(message)
