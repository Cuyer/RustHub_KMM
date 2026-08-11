package pl.cuyer.rusthub.util

import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.model.IntegrityErrorCode
import com.google.firebase.FirebaseException
import com.google.firebase.appcheck.FirebaseAppCheck
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import java.io.IOException
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor() {

    actual suspend fun currentToken(): AppCheckTokenResult {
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
                val token = FirebaseAppCheck.getInstance()
                    .getAppCheckToken(false).await().token
                if (token.isNullOrBlank()) {
                    // A call that succeeds but yields an empty token is not a
                    // device or network problem, so it gets its own detail
                    // rather than being folded into an exception path.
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
                    message = "token_success attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "totalMs=${totalMark.elapsedNow().inWholeMilliseconds}",
                )
                return outcome
            }

            val failure = outcome as AppCheckTokenResult.Failure
            lastFailure = failure
            val isLastAttempt = attempt == MAX_RETRIES - 1
            if (!failure.reason.isTransient || isLastAttempt) {
                logAppCheckToken(
                    message = "token_failed attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "totalMs=${totalMark.elapsedNow().inWholeMilliseconds} " +
                        "reason=${failure.reason.code} detail=${failure.detail} " +
                        "transient=${failure.reason.isTransient}",
                    warn = true,
                    throwable = throwable,
                )
                // Only report what we could not classify. A device without Play
                // services is a supported environment, not a crash to triage,
                // and reporting it drowns the Crashlytics signal.
                if (failure.reason == AppCheckFailureReason.UNKNOWN && throwable != null) {
                    CrashReporter.recordException(throwable)
                }
                return failure
            }

            logAppCheckToken(
                message = "token_retry attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                    "delayMs=$currentDelay reason=${failure.reason.code} detail=${failure.detail}",
                warn = true,
                throwable = throwable,
            )
            delay(currentDelay)
            currentDelay *= 2
        }
        return lastFailure
    }

    /**
     * Classify an App Check failure into something the UI can talk about.
     *
     * Two distinct failure families reach us, and only one of them was ever
     * handled before:
     *
     *  * **Play Integrity** — `IntegrityServiceException` carrying an
     *    [IntegrityErrorCode].
     *  * **Firebase's own attestation round-trips** — `PlayIntegrityAppCheckProvider`
     *    calls `firebaseappcheck.googleapis.com` twice (once to fetch the
     *    challenge, once to exchange the integrity token), and those throw
     *    `IOException` or [FirebaseException], never an
     *    `IntegrityServiceException`. On a network that blocks Google this is
     *    the *first* thing to fail, so it is the path a mainland-China user
     *    actually hits — and the one that used to fall through to a bare
     *    "network error".
     *
     * The whole cause chain is walked because the SDK wraps these at varying
     * depths depending on which continuation failed.
     */
    private fun classify(error: Throwable): AppCheckTokenResult.Failure {
        var firebaseFailure: AppCheckTokenResult.Failure? = null
        var ioFailure: AppCheckTokenResult.Failure? = null

        var next: Throwable? = error
        var depth = 0
        while (next != null && depth < MAX_CAUSE_DEPTH) {
            val current = next
            when (current) {
                // Most specific wins: an integrity code says exactly what is
                // wrong with the device, so return as soon as one is found.
                is IntegrityServiceException -> return fromIntegrityErrorCode(current.errorCode)
                is IOException -> if (ioFailure == null) {
                    ioFailure = AppCheckTokenResult.Failure(
                        reason = AppCheckFailureReason.ATTESTATION_UNREACHABLE,
                        detail = "io:${current::class.simpleName}",
                    )
                }
                is FirebaseException -> if (firebaseFailure == null) {
                    firebaseFailure = fromFirebaseException(current)
                }
            }
            // A self-referencing cause is legal and would spin forever.
            next = current.cause?.takeIf { it !== current }
            depth++
        }

        return ioFailure
            ?: firebaseFailure
            ?: AppCheckTokenResult.Failure(
                reason = AppCheckFailureReason.UNKNOWN,
                detail = error::class.simpleName ?: "unknown",
            )
    }

    /**
     * Maps every code in `IntegrityErrorCode` as of Play Integrity 1.6.0. The
     * `else` branch exists for codes added by a future upgrade, not because any
     * current one is unhandled.
     */
    private fun fromIntegrityErrorCode(errorCode: Int): AppCheckTokenResult.Failure {
        val reason = when (errorCode) {
            IntegrityErrorCode.PLAY_STORE_NOT_FOUND,
            IntegrityErrorCode.PLAY_STORE_VERSION_OUTDATED ->
                AppCheckFailureReason.PLAY_STORE_MISSING

            IntegrityErrorCode.PLAY_STORE_ACCOUNT_NOT_FOUND ->
                AppCheckFailureReason.PLAY_STORE_ACCOUNT_MISSING

            IntegrityErrorCode.PLAY_SERVICES_NOT_FOUND,
            IntegrityErrorCode.PLAY_SERVICES_VERSION_OUTDATED ->
                AppCheckFailureReason.PLAY_SERVICES_MISSING

            IntegrityErrorCode.API_NOT_AVAILABLE,
            IntegrityErrorCode.CANNOT_BIND_TO_SERVICE ->
                AppCheckFailureReason.INTEGRITY_API_UNAVAILABLE

            IntegrityErrorCode.APP_NOT_INSTALLED,
            IntegrityErrorCode.APP_UID_MISMATCH ->
                AppCheckFailureReason.APP_INSTALL_UNVERIFIED

            IntegrityErrorCode.NETWORK_ERROR,
            IntegrityErrorCode.GOOGLE_SERVER_UNAVAILABLE ->
                AppCheckFailureReason.ATTESTATION_UNREACHABLE

            IntegrityErrorCode.TOO_MANY_REQUESTS ->
                AppCheckFailureReason.RATE_LIMITED

            // Nonce and cloud-project problems are ours, not the user's: the
            // nonce is built by Firebase from our project number.
            IntegrityErrorCode.CLOUD_PROJECT_NUMBER_IS_INVALID,
            IntegrityErrorCode.NONCE_TOO_SHORT,
            IntegrityErrorCode.NONCE_TOO_LONG,
            IntegrityErrorCode.NONCE_IS_NOT_BASE64 ->
                AppCheckFailureReason.CONFIGURATION

            IntegrityErrorCode.CLIENT_TRANSIENT_ERROR,
            IntegrityErrorCode.INTERNAL_ERROR ->
                AppCheckFailureReason.UNKNOWN

            else -> AppCheckFailureReason.UNKNOWN
        }
        return AppCheckTokenResult.Failure(reason = reason, detail = "integrity:$errorCode")
    }

    /**
     * `NetworkClient` reports its failures as a bare [FirebaseException] with a
     * formatted message and no error code to read, so the message is the only
     * discriminator available. Anything unmatched stays
     * [AppCheckFailureReason.UNKNOWN] rather than being guessed at.
     */
    private fun fromFirebaseException(error: FirebaseException): AppCheckTokenResult.Failure {
        val message = error.message.orEmpty()
        val reason = when {
            message.contains(FIREBASE_TOO_MANY_ATTEMPTS, ignoreCase = true) ->
                AppCheckFailureReason.RATE_LIMITED
            else -> AppCheckFailureReason.UNKNOWN
        }
        // `Error returned from API. code: <n> body: <…>` carries the whole
        // response body, which can be a full HTML error page. Truncated so a
        // breadcrumb stays a breadcrumb.
        return AppCheckTokenResult.Failure(
            reason = reason,
            detail = "firebase:${message.take(MAX_DETAIL_LENGTH)}",
        )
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

        /** Depth cap so a pathological cause chain cannot spin the loop. */
        private const val MAX_CAUSE_DEPTH = 8

        /** Keeps a diagnostic detail loggable rather than a response dump. */
        private const val MAX_DETAIL_LENGTH = 200

        /**
         * Literal from `com.google.firebase.appcheck.internal.NetworkClient`,
         * thrown when its own `RetryManager` is still backing off from earlier
         * failures. Verified against firebase-appcheck 19.4.0.
         */
        private const val FIREBASE_TOO_MANY_ATTEMPTS = "Too many attempts"
    }
}
