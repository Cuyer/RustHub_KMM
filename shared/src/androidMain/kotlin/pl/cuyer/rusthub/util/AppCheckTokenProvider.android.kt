package pl.cuyer.rusthub.util

import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.model.IntegrityErrorCode
import com.google.firebase.FirebaseException
import com.google.firebase.appcheck.AppCheckToken
import com.google.firebase.appcheck.FirebaseAppCheck
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import java.io.IOException
import kotlin.time.TimeMark
import kotlin.time.TimeSource

actual class AppCheckTokenProvider actual constructor() {

    actual suspend fun currentToken(budgetMs: Long, forceRefresh: Boolean): AppCheckTokenResult {
        val totalMark = TimeSource.Monotonic.markNow()

        if (isWedged) {
            return limitedUseToken(budgetMs, totalMark)
        }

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
                // The task is held so the timeout branch can ask the SDK — not
                // our own continuation — whether the mint is still running.
                // `await` losing its race says nothing about the task;
                // `isComplete` says everything, and that difference is what
                // separates InFlight from a real failure.
                val started: Task<AppCheckToken> =
                    FirebaseAppCheck.getInstance().getAppCheckToken(forceRefresh)
                val appCheckToken = withTimeoutOrNull(remaining) { started.await() }
                when {
                    appCheckToken != null -> {
                        val token = appCheckToken.token
                        if (token.isNullOrBlank()) {
                            // A call that succeeds but yields an empty token is
                            // not a device or network problem, so it gets its
                            // own detail rather than being folded into an
                            // exception path.
                            AppCheckTokenResult.Failure(
                                reason = AppCheckFailureReason.UNKNOWN,
                                detail = "blank_token",
                            )
                        } else {
                            AppCheckTokenResult.Success(token)
                        }
                    }
                    // The budget expired with attestation still running. The
                    // SDK keeps going and caches what it mints, so this is a
                    // warm token for the next caller, not a failure.
                    !started.isComplete -> AppCheckTokenResult.InFlight
                    // Settled in the sliver between the timeout firing and this
                    // read. Rare, and indistinguishable from a plain overrun
                    // from here; either way the next caller gets the cached
                    // result, so it is reported as the overrun it was.
                    else -> AppCheckTokenResult.Failure(
                        reason = AppCheckFailureReason.TIMEOUT,
                        detail = "budgetMs=$budgetMs",
                    )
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
                onFetchSettled()
                logAppCheckToken(
                    message = "token_success attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "totalMs=$totalMillis budgetMs=$budgetMs",
                )
                return outcome
            }

            if (outcome is AppCheckTokenResult.InFlight) {
                onFetchStillRunning(totalMark)
                logAppCheckToken(
                    message = "token_in_flight attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "totalMs=$totalMillis budgetMs=$budgetMs",
                )
                // The budget is gone by construction, so there is nothing to
                // retry with even if a retry could help — including the
                // limited-use path, when this outcome is the one that latched
                // the wedge. The next call takes that path from the top with a
                // full budget to spend on it.
                return outcome
            }

            // Anything reaching here settled one way or another, so whatever
            // else went wrong, no fetch of ours is outstanding.
            onFetchSettled()

            val failure = outcome as AppCheckTokenResult.Failure
            lastFailure = failure

            val nextAttemptCost = currentDelay + MIN_ATTEMPT_BUDGET_MS
            val budgetAllowsRetry =
                totalMark.elapsedNow().inWholeMilliseconds + nextAttemptCost <= budgetMs
            val isLastAttempt = attemptNumber == MAX_ATTEMPTS
            if (!failure.retryable || isLastAttempt || !budgetAllowsRetry) {
                logAppCheckToken(
                    message = "token_failed attempt=$attemptNumber elapsedMs=$elapsedMillis " +
                        "totalMs=$totalMillis budgetMs=$budgetMs " +
                        "reason=${failure.reason.code} detail=${failure.detail} " +
                        "retryable=${failure.retryable} " +
                        "budgetAllowedRetry=$budgetAllowsRetry",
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
                    "totalMs=$totalMillis delayMs=$currentDelay " +
                    "reason=${failure.reason.code} detail=${failure.detail}",
                warn = true,
                throwable = throwable,
            )
            delay(currentDelay)
            currentDelay *= 2
        }
        return lastFailure
    }

    actual fun warm() {
        // A wedged process has nothing to warm: the limited-use tokens it is
        // reduced to are single-use and are never cached by the SDK.
        if (isWedged) return
        runCatching { FirebaseAppCheck.getInstance().getAppCheckToken(false) }
            .onSuccess { logAppCheckToken("warm_started") }
            .onFailure { logAppCheckToken("warm_failed detail=${it::class.simpleName}", warn = true) }
    }

    /**
     * Route around a permanently stuck fetch.
     *
     * `DefaultFirebaseAppCheck` keeps one `cachedTokenTask` and hands it to
     * every caller — its own refresher included — for as long as it is
     * incomplete. Nothing public clears it: `resetAppCheckState()` nulls the
     * provider, the factory and the cached *token*, but not the task, and the
     * SDK only replaces it once it completes or is cancelled. Meanwhile
     * `NetworkClient` opens its connections with a bare `url.openConnection()`
     * (no connect or read timeout, so both are infinite) and blocks on an
     * untimed `Tasks.await` for the heartbeat header before writing either
     * HTTPS leg's body. One fetch that never returns therefore wedges
     * attestation for the whole process, permanently.
     *
     * `getLimitedUseAppCheckToken()` is the only public call that skips
     * `cachedTokenTask` and goes straight to the provider, which is what makes
     * it the escape. It is strictly a fallback: the token is single-use, short
     * lived, and never cached, so every request on this path pays a full mint.
     *
     * Assumes the backend verifies App Check tokens the standard way — a
     * limited-use token is an ordinary App Check JWT and passes that. A backend
     * that has opted into replay protection would consume it instead; if
     * `thedome` ever does, this path needs revisiting.
     *
     * Verified against firebase-appcheck 19.4.0 and 19.4.1.
     */
    private suspend fun limitedUseToken(
        budgetMs: Long,
        totalMark: TimeMark,
    ): AppCheckTokenResult {
        val remaining = budgetMs - totalMark.elapsedNow().inWholeMilliseconds
        if (remaining < MIN_ATTEMPT_BUDGET_MS) {
            return AppCheckTokenResult.InFlight
        }
        return try {
            val task = FirebaseAppCheck.getInstance().getLimitedUseAppCheckToken()
            val appCheckToken = withTimeoutOrNull(remaining) { task.await() }
            val token = appCheckToken?.token
            val totalMillis = totalMark.elapsedNow().inWholeMilliseconds
            when {
                !token.isNullOrBlank() -> {
                    logAppCheckToken(
                        message = "limited_use_success totalMs=$totalMillis budgetMs=$budgetMs",
                        warn = true,
                    )
                    AppCheckTokenResult.Success(token)
                }
                appCheckToken == null && !task.isComplete -> {
                    logAppCheckToken(
                        message = "limited_use_in_flight totalMs=$totalMillis budgetMs=$budgetMs",
                        warn = true,
                    )
                    AppCheckTokenResult.InFlight
                }
                else -> AppCheckTokenResult.Failure(
                    reason = AppCheckFailureReason.UNKNOWN,
                    detail = "limited_use_blank_token",
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val failure = classify(e)
            logAppCheckToken(
                message = "limited_use_failed reason=${failure.reason.code} " +
                    "detail=${failure.detail}",
                warn = true,
                throwable = e,
            )
            failure
        }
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
                is IntegrityServiceException -> return fromIntegrityException(current)
                // The SDK could not parse what firebaseappcheck.googleapis.com
                // sent back - an HTML error page from the edge, a captive
                // portal - and has already put its own RetryManager into
                // backoff for it (two to three seconds after one failure).
                // Retrying inside this budget cannot succeed: it only meets
                // that backoff and comes back as "Too many attempts", which
                // was then filed as a rate limit with the cause lost
                // (2026-09-25). Stays UNKNOWN so the throwable, whose stack
                // names which of the SDK's parses failed, is what Crashlytics
                // gets; `retryable` is what stops the retry.
                is JSONException -> return AppCheckTokenResult.Failure(
                    reason = AppCheckFailureReason.UNKNOWN,
                    detail = "malformed_response:${current::class.simpleName}",
                    retryable = false,
                )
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
     * Keeps the exception itself when Play says it can fix it: the outdated
     * Play Store or services, the missing Google account, a Play network error.
     * Play's fix-it dialog (`IntegrityRemediator`) needs that very exception,
     * so it rides to the sign-in screen as the failure's cause.
     */
    private fun fromIntegrityException(
        error: IntegrityServiceException,
    ): AppCheckTokenResult.Failure {
        val failure = fromIntegrityErrorCode(error.errorCode)
        if (!error.isRemediable) return failure
        return failure.copy(
            detail = "${failure.detail}$REMEDIABLE_DETAIL_SUFFIX",
            remediableCause = error,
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
            // An HTTP error from the attestation endpoints is a project-side
            // problem, not a device one: a 400/403/404 here means the app, the
            // API key or the App Check registration is wrong, and it will be
            // wrong on the next attempt too. Classifying it UNKNOWN made it
            // "transient", so it was retried into the SDK's own RetryManager
            // backoff (exponential to 4 h, a flat day for 400/404) and came
            // back as "Too many attempts" — telling the user they were rate
            // limited when the truth was a misconfiguration, and filing a
            // Crashlytics report for it every time.
            //
            // "App attestation failed" is Play's verdict on this device or
            // install - an unlocked bootloader, a custom ROM, a build that did
            // not come from Play - and it will be the same verdict on every
            // request. The copy has to say "reinstall from Google Play", not
            // blame the project: seen 2026-09-25 on a device that got it the
            // moment attestation first reached Google.
            message.contains(FIREBASE_API_ERROR, ignoreCase = true) ->
                if (message.contains(FIREBASE_ATTESTATION_FAILED, ignoreCase = true)) {
                    AppCheckFailureReason.APP_INSTALL_UNVERIFIED
                } else {
                    AppCheckFailureReason.CONFIGURATION
                }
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

        /**
         * Cap on attempts within one call. The budget is the real limit; this
         * only stops a pathological fast-failing chain from spinning.
         */
        private const val MAX_ATTEMPTS = 3
        private const val INITIAL_DELAY_MS = 1000L

        /**
         * Least remaining budget worth starting an attempt with. Below this an
         * attempt can only end in a timeout, so it would cost the wait and
         * return nothing. Deliberately well under a cold mint (measured 2.7 s
         * to 7.3 s for Play Integrity's middle leg alone): the attempts this
         * still admits are the fast failures — no network, no Play Store —
         * which are exactly the ones a retry can resolve.
         */
        private const val MIN_ATTEMPT_BUDGET_MS = 1_500L

        /**
         * How long attestation must go unresolved before the process is treated
         * as wedged. Only consecutive [AppCheckTokenResult.InFlight] outcomes
         * count: a fetch that settles, even into a failure, proves nothing is
         * stuck. Generous, because a slow cold mint on a bad network must not
         * be mistaken for a hang.
         */
        private const val WEDGE_THRESHOLD_MS = 120_000L

        /** Depth cap so a pathological cause chain cannot spin the loop. */
        private const val MAX_CAUSE_DEPTH = 8

        /** Keeps a diagnostic detail loggable rather than a response dump. */
        private const val MAX_DETAIL_LENGTH = 200

        /** Marks, in logs, an integrity error Play offered to fix. */
        private const val REMEDIABLE_DETAIL_SUFFIX = ":remediable"

        /**
         * Literal from `com.google.firebase.appcheck.internal.NetworkClient`,
         * thrown when its own `RetryManager` is still backing off from earlier
         * failures. Verified against firebase-appcheck 19.4.0 and 19.4.1,
         * which are byte-for-byte identical in every behaviour this file
         * depends on.
         */
        private const val FIREBASE_TOO_MANY_ATTEMPTS = "Too many attempts"

        /**
         * Literal prefix from the same class for a non-2xx response from
         * `firebaseappcheck.googleapis.com`: `Error returned from API. code: …`.
         */
        private const val FIREBASE_API_ERROR = "Error returned from API"

        /**
         * Body of the 403 `firebaseappcheck.googleapis.com` answers when the
         * Play Integrity verdict does not qualify: the device or the install,
         * never the project.
         */
        private const val FIREBASE_ATTESTATION_FAILED = "App attestation failed"

        /**
         * When the currently unresolved run of fetches began, or null when the
         * last fetch settled. Process-wide because the thing it tracks is:
         * `cachedTokenTask` is one field on one SDK singleton.
         */
        private val unresolvedSince = MutableStateFlow<TimeMark?>(null)

        /**
         * Latched once and never cleared. A `cachedTokenTask` that hangs stays
         * hung for the life of the process — the SDK replaces it only once it
         * completes or is cancelled, and neither will happen — so re-probing
         * the normal path could only burn another budget confirming it.
         */
        private val wedged = MutableStateFlow(false)

        val isWedged: Boolean get() = wedged.value

        /** A fetch settled, so nothing is stuck. */
        fun onFetchSettled() {
            unresolvedSince.update { null }
        }

        /** A fetch outlived its budget without settling. */
        fun onFetchStillRunning(attemptStart: TimeMark) {
            // Two overlapping calls keep the earlier start: the unresolved run
            // began when the first of them did. The elvis only fires if a fetch
            // settled in between, and a settled fetch means nothing is stuck.
            unresolvedSince.compareAndSet(expect = null, update = attemptStart)
            val since = unresolvedSince.value ?: attemptStart
            // The compare-and-set latches exactly once, so the log below is
            // written once however many calls cross the threshold together.
            if (since.elapsedNow().inWholeMilliseconds >= WEDGE_THRESHOLD_MS &&
                wedged.compareAndSet(expect = false, update = true)
            ) {
                CrashReporter.log(
                    "[app_check_diag] wedged unresolvedForMs=" +
                        "${since.elapsedNow().inWholeMilliseconds} " +
                        "switching to limited-use tokens",
                )
            }
        }
    }
}
