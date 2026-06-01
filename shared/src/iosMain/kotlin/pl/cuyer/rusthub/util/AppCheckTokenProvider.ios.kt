package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import kotlin.coroutines.resume
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor(
    private val stringProvider: StringProvider,
    private val snackbarController: SnackbarController,
) {

    actual suspend fun currentToken(): String? {
        if (!IosAppCheckBridge.isConfigured) {
            logAppCheckToken(
                message = "token_unavailable_bridge_not_configured",
                warn = true,
            )
            return null
        }

        var currentDelay = INITIAL_DELAY_MS
        val totalMark = TimeSource.Monotonic.markNow()
        repeat(MAX_RETRIES) { attempt ->
            val attemptNumber = attempt + 1
            val attemptMark = TimeSource.Monotonic.markNow()
            try {
                val token = requestToken(forceRefresh = attempt > 0)
                val elapsedMillis = attemptMark.elapsedNow().inWholeMilliseconds
                if (!token.isNullOrBlank()) {
                    logAppCheckToken(
                        message = "token_success attempt=$attemptNumber " +
                            "elapsedMs=$elapsedMillis " +
                            "totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                    )
                    return token
                }

                logAppCheckToken(
                    message = "token_missing attempt=$attemptNumber elapsedMs=$elapsedMillis",
                    warn = true,
                )
                if (attempt == MAX_RETRIES - 1) {
                    logAppCheckToken(
                        message = "token_failed attempts=$MAX_RETRIES " +
                            "totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                        warn = true,
                    )
                    return null
                }
                delay(currentDelay)
                currentDelay *= 2
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val elapsedMillis = attemptMark.elapsedNow().inWholeMilliseconds
                if (attempt == MAX_RETRIES - 1) {
                    logAppCheckToken(
                        message = "token_failed attempt=$attemptNumber " +
                            "elapsedMs=$elapsedMillis " +
                            "totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                        warn = true,
                        throwable = e,
                    )
                    CrashReporter.recordException(e)
                    return null
                }
                logAppCheckToken(
                    message = "token_retry attempt=$attemptNumber " +
                        "elapsedMs=$elapsedMillis delayMs=$currentDelay",
                    warn = true,
                    throwable = e,
                )
                delay(currentDelay)
                currentDelay *= 2
            }
        }
        return null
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
    }
}

private class AppCheckBridgeException(message: String) : RuntimeException(message)
