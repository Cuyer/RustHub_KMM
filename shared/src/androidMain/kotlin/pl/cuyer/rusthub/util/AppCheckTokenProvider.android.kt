package pl.cuyer.rusthub.util

import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.model.IntegrityErrorCode
import com.google.firebase.appcheck.FirebaseAppCheck
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor(
    private val stringProvider: StringProvider,
    private val snackbarController: SnackbarController,
) {

    actual suspend fun currentToken(): String? {
        var currentDelay = INITIAL_DELAY_MS
        val totalMark = TimeSource.Monotonic.markNow()
        repeat(MAX_RETRIES) { attempt ->
            val attemptNumber = attempt + 1
            val attemptMark = TimeSource.Monotonic.markNow()
            try {
                val token = FirebaseAppCheck.getInstance()
                    .getAppCheckToken(false).await().token
                val elapsedMillis = attemptMark.elapsedNow().inWholeMilliseconds
                if (!token.isNullOrBlank()) {
                    logAppCheckToken(
                        message = "token_success attempt=$attemptNumber " +
                            "elapsedMs=$elapsedMillis totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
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
                if (notifyGoogleAppsRequired(e)) {
                    logAppCheckToken(
                        message = "token_blocked_google_apps_required attempt=$attemptNumber " +
                            "elapsedMs=$elapsedMillis totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                        warn = true,
                        throwable = e,
                    )
                    CrashReporter.recordException(e)
                    return null
                }

                if (!isRetryable(e) || attempt == MAX_RETRIES - 1) {
                    logAppCheckToken(
                        message = "token_failed attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                            "totalMs=${totalMark.elapsedNow().inWholeMilliseconds} retryable=${isRetryable(e)}",
                        warn = true,
                        throwable = e,
                    )
                    CrashReporter.recordException(e)
                    return null
                }

                logAppCheckToken(
                    message = "token_retry attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "delayMs=$currentDelay",
                    warn = true,
                    throwable = e,
                )
                delay(currentDelay)
                currentDelay *= 2
            }
        }
        return null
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

    private suspend fun notifyGoogleAppsRequired(e: Exception): Boolean {
        val integrityCause = integrityCause(e)
        return when (integrityCause?.errorCode) {
            IntegrityErrorCode.PLAY_STORE_NOT_FOUND,
            IntegrityErrorCode.PLAY_STORE_VERSION_OUTDATED -> {
                withContext(Dispatchers.Main.immediate) {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            stringProvider.get(SharedRes.strings.play_store_required)
                        )
                    )
                }
                true
            }
            IntegrityErrorCode.PLAY_STORE_ACCOUNT_NOT_FOUND -> {
                withContext(Dispatchers.Main.immediate) {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            stringProvider.get(SharedRes.strings.play_store_sign_in_required)
                        )
                    )
                }
                true
            }
            IntegrityErrorCode.PLAY_SERVICES_NOT_FOUND,
            IntegrityErrorCode.PLAY_SERVICES_VERSION_OUTDATED -> {
                withContext(Dispatchers.Main.immediate) {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            stringProvider.get(SharedRes.strings.play_services_required)
                        )
                    )
                }
                true
            }
            else -> false
        }
    }

    private fun isRetryable(e: Exception): Boolean {
        val integrityCause = integrityCause(e)
        return integrityCause?.errorCode in listOf(
            IntegrityErrorCode.NETWORK_ERROR,
            IntegrityErrorCode.TOO_MANY_REQUESTS,
            IntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE,
            IntegrityErrorCode.CLIENT_TRANSIENT_ERROR,
            IntegrityErrorCode.INTERNAL_ERROR
        )
    }

    private fun integrityCause(e: Throwable): IntegrityServiceException? {
        return e as? IntegrityServiceException
            ?: e.cause as? IntegrityServiceException
    }

    private companion object {
        private const val TAG = "app_check_diag"
        private const val MAX_RETRIES = 3
        private const val INITIAL_DELAY_MS = 1000L
    }
}
