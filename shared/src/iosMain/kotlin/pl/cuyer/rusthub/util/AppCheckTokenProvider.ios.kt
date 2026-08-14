package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.coroutines.resume
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor() {

    actual suspend fun currentToken(): AppCheckTokenResult {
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

        var currentDelay = INITIAL_DELAY_MS
        val totalMark = TimeSource.Monotonic.markNow()
        var lastFailure = AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.UNKNOWN,
            detail = "no_attempt_completed",
        )
        repeat(MAX_RETRIES) { attempt ->
            val attemptNumber = attempt + 1
            val attemptMark = TimeSource.Monotonic.markNow()
            var throwable: Throwable? = null
            val outcome: AppCheckTokenResult = try {
                val token = requestToken(forceRefresh = attempt > 0)
                if (token.isNullOrBlank()) {
                    AppCheckTokenResult.Failure(
                        reason = AppCheckFailureReason.UNKNOWN,
                        detail = "blank_token",
                    )
                } else {
                    AppCheckTokenResult.Success(token)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throwable = e
                classify(e)
            }

            val elapsedMillis = attemptMark.elapsedNow().inWholeMilliseconds
            if (outcome is AppCheckTokenResult.Success) {
                logAppCheckToken(
                    message = "token_success attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis " +
                        "totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                )
                return outcome
            }

            val failure = outcome as AppCheckTokenResult.Failure
            lastFailure = failure
            val isLastAttempt = attempt == MAX_RETRIES - 1
            if (!failure.reason.isTransient || isLastAttempt) {
                logAppCheckToken(
                    message = "token_failed attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis " +
                        "totalMs=${totalMark.elapsedNow().inWholeMilliseconds} " +
                        "reason=${failure.reason.code} detail=${failure.detail}",
                    warn = true,
                    throwable = throwable,
                )
                if (failure.reason == AppCheckFailureReason.UNKNOWN && throwable != null) {
                    CrashReporter.recordException(throwable)
                }
                return failure
            }

            logAppCheckToken(
                message = "token_retry attempt=$attemptNumber " +
                    "elapsedMs=$elapsedMillis delayMs=$currentDelay reason=${failure.reason.code}",
                warn = true,
                throwable = throwable,
            )
            delay(currentDelay)
            currentDelay *= 2
        }
        return lastFailure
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

    private companion object {
        private const val TAG = "app_check_diag"
        private const val MAX_RETRIES = 3
        private const val INITIAL_DELAY_MS = 1000L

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
