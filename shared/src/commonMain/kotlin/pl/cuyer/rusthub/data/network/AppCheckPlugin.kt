package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import io.ktor.client.call.HttpClientCall
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.discardRemaining
import io.ktor.http.encodedPath
import io.ktor.util.AttributeKey
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.CrashReporter
import kotlin.time.TimeSource

const val APP_CHECK_HEADER = "X-Firebase-AppCheck"
private const val TAG = "app_check_diag"

/**
 * Upper bound on how long a sign-in request will wait for an App Check token.
 *
 * Only the attested routes ask for a token at all (see [requiresAppCheckToken]): the
 * calls that create a session or send email. Google advises allowing at least a
 * minute for a Play Integrity token, and a cold mint measured close to 8 s end to end
 * on a Galaxy A53 even when nothing was wrong, so sign-in now waits the minute rather
 * than failing a user whose device is merely slow to attest. The screens say
 * "Verifying your device…" while it does (`isVerifyingDevice`).
 *
 * The 8 s this replaced was sized for every request in the app, splash-screen loads
 * included, where a minute would have been unacceptable. Those requests no longer
 * wait for attestation at all.
 *
 * This runs in the request pipeline, which completes *before*
 * [io.ktor.client.plugins.HttpTimeout] installs its killer on the send pipeline, so the
 * wait is not counted against `requestTimeoutMillis` and nothing else bounds it: the
 * backstop below is what stops a hung provider. Giving up is still cheap:
 * `FirebaseAppCheck.getAppCheckToken` hands every caller the same in-flight `Task`,
 * and abandoning our `await` neither cancels that fetch nor discards its result.
 */
private const val TOKEN_BUDGET_MILLIS = 60_000L

/**
 * Slack on top of [TOKEN_BUDGET_MILLIS] before the pipeline stops waiting
 * regardless.
 *
 * The provider enforces [TOKEN_BUDGET_MILLIS] itself and reports what it found;
 * this exists only so a bug in that enforcement cannot hang the request
 * pipeline, which is the failure mode the 32 s incident above was made of. In
 * normal operation it never fires on time. It does fire late, when the process
 * was frozen mid-wait, and [backstopFailure] reads that as the suspension it
 * was rather than as a hang.
 */
private const val TOKEN_BUDGET_GRACE_MILLIS = 500L

/** When the pipeline stops waiting for a token, whatever the provider says. */
private const val BACKSTOP_MILLIS = TOKEN_BUDGET_MILLIS + TOKEN_BUDGET_GRACE_MILLIS

/**
 * How far past [BACKSTOP_MILLIS] its timer may fire before the overshoot is
 * read as the process having been suspended rather than the provider having
 * hung. A busy dispatcher delays a timer by fractions of a second; a frozen
 * process delays it by however long it was frozen. See [backstopFailure].
 */
private const val SUSPENDED_WAIT_SLACK_MILLIS = 5_000L

/**
 * Extra time a request waits when [TOKEN_BUDGET_MILLIS] ran out with the mint
 * still in flight.
 *
 * Asking again costs no Play Integrity call: the SDK hands every caller the
 * same incomplete task, so this attaches to the fetch already running rather
 * than starting one. The only thing spent is patience.
 *
 * It is spent because the alternative is worse. Failing on an
 * [AppCheckTokenResult.InFlight] tells the user their request did not work
 * while the thing that would have made it work is seconds from finishing, and
 * what they do next is tap again - which *is* a new request, and a new mint
 * attempt. Production sessions on 2026-09-03 show exactly that: one made seven
 * attempts in ninety-two seconds without ever succeeding, and one fired four
 * `auth_started` events across two providers and completed none. The retries
 * that failure provokes are the amplifier this budget exists to avoid.
 *
 * Kept at four seconds now that [TOKEN_BUDGET_MILLIS] is a minute: the budget
 * already covers a cold mint several times over, so this only catches the tail of
 * a mint that finished just after it. The worst case a user can feel is the two
 * added together.
 */
private const val IN_FLIGHT_GRACE_MILLIS = 4_000L

/**
 * Header used to send a shared-secret bypass value that the backend matches
 * against its configured `appCheckBypassToken`. When a non-blank bypass token
 * is provided to [AppCheckPluginConfig], the plugin sends this header instead
 * of fetching a Firebase App Check token, bypassing Play Integrity entirely.
 *
 * This path exists for benchmark / baseline-profile runs where Play Integrity
 * round-trips would dominate the measurements (and can fail outright on
 * emulators / GMD images). The token MUST be empty in shipped release builds.
 */
const val APP_CHECK_BYPASS_HEADER = "X-AppCheck-Bypass"

/**
 * The routes the backend verifies App Check on: the calls that create a session or
 * send email (thedome's `attested { }` blocks, pinned by its `AttestedRoutesTest`).
 * Only these fetch and carry a token. Every other route rests on the JWT and the
 * rate limiters, so asking for a token there would only make the user wait for a
 * Play Integrity mint the backend never reads.
 *
 * This list must stay a **superset** of the server's attested list. A route attested
 * there but missing here gets a bare request and a 403. So: to attest a new route, add
 * it here first and ship (the server ignores a token on a route it does not attest),
 * wait until that release is what people run, then attest it on the server; to stop
 * attesting one, drop it on the server first, then here. Paths are matched exactly, so the base URL
 * must not carry a path prefix (it does not: `NetworkConstants.BASE_URL` is a root).
 */
private val AppCheckAttestedPaths = setOf(
    "/auth/register",
    "/auth/anonymous",
    "/auth/login",
    "/auth/google",
    "/auth/apple",
    "/auth/vk",
    "/auth/email-exists",
    "/auth/forgot-password",
    "/auth/restore/authentication/options",
    "/auth/restore/authentication/verify",
)

/** Whether [path] must carry [APP_CHECK_HEADER] to be answered. */
internal fun requiresAppCheckToken(path: String): Boolean {
    val normalizedPath = if (path.startsWith("/")) path else "/$path"
    return normalizedPath in AppCheckAttestedPaths
}

/** Marks a request that was already resent once with a fresh App Check token. */
internal val AppCheckResendKey = AttributeKey<Unit>("RustHubAppCheckResend")

class AppCheckPluginConfig {
    lateinit var provider: AppCheckTokenProvider

    /**
     * Optional shared-secret bypass token. When non-blank, the plugin skips
     * [AppCheckTokenProvider.currentToken] entirely and instead attaches the
     * value to every outgoing request via [APP_CHECK_BYPASS_HEADER]. Default
     * (null/blank) preserves the original Firebase App Check flow.
     */
    var bypassToken: String? = null
}

@OptIn(InternalAPI::class)
val AppCheckPlugin = createClientPlugin("AppCheckPlugin", ::AppCheckPluginConfig) {
    val provider = pluginConfig.provider
    val bypassToken = pluginConfig.bypassToken?.takeIf { it.isNotBlank() }
    val refresher = AppCheckRefreshCoordinator(fetch = { forceRefresh ->
        // Same budget and backstop as the request-time fetch below: a null
        // here means the backstop fired, and it is read the same way there.
        val mark = TimeSource.Monotonic.markNow()
        withTimeoutOrNull(BACKSTOP_MILLIS) {
            provider.currentToken(TOKEN_BUDGET_MILLIS, forceRefresh)
        } ?: appCheckFailureFor(null, waitedMillis = mark.elapsedNow().inWholeMilliseconds)
    })

    onRequest { request, _ ->
        if (!requiresAppCheckToken(request.url.encodedPath)) {
            // Asking for nothing costs no mint, which is the point: the backend
            // does not read a token here, so waiting for one only delayed the
            // request and could fail it.
            request.recordRustHubAppCheckTiming(
                elapsedMillis = 0L,
                result = APP_CHECK_RESULT_EXEMPT,
            )
            return@onRequest
        }
        if (bypassToken != null) {
            request.recordRustHubAppCheckTiming(
                elapsedMillis = 0L,
                result = APP_CHECK_RESULT_BYPASS,
            )
            request.headers.append(APP_CHECK_BYPASS_HEADER, bypassToken)
            return@onRequest
        }
        val tokenMark = TimeSource.Monotonic.markNow()
        // A null here means the backstop fired — the provider owns the real
        // budget and reports its own outcomes, so null means it failed to
        // honour that contract.
        val firstAsk = withTimeoutOrNull(BACKSTOP_MILLIS) {
            provider.currentToken(TOKEN_BUDGET_MILLIS)
        }
        val result = if (firstAsk is AppCheckTokenResult.InFlight) {
            // Wait on the fetch that is already running instead of failing in
            // front of it — see IN_FLIGHT_GRACE_MILLIS. Falling back to the
            // first outcome keeps the reason `preparing` when the grace expires
            // too: the mint is still running, and calling that a timeout would
            // name the wrong thing.
            withTimeoutOrNull(IN_FLIGHT_GRACE_MILLIS + TOKEN_BUDGET_GRACE_MILLIS) {
                provider.currentToken(IN_FLIGHT_GRACE_MILLIS)
            } ?: firstAsk
        } else {
            firstAsk
        }
        val elapsedMillis = tokenMark.elapsedNow().inWholeMilliseconds

        if (result is AppCheckTokenResult.Success && result.token.isNotBlank()) {
            request.recordRustHubAppCheckTiming(
                elapsedMillis = elapsedMillis,
                result = APP_CHECK_RESULT_TOKEN,
            )
            request.headers.append(APP_CHECK_HEADER, result.token)
            return@onRequest
        }

        val failure = appCheckFailureFor(result, waitedMillis = elapsedMillis)
        request.recordRustHubAppCheckTiming(
            elapsedMillis = elapsedMillis,
            result = when (failure.reason) {
                AppCheckFailureReason.PREPARING -> APP_CHECK_RESULT_PREPARING
                AppCheckFailureReason.TIMEOUT -> APP_CHECK_RESULT_TIMEOUT
                else -> APP_CHECK_RESULT_MISSING
            },
        )
        logMissingToken(request, elapsedMillis, failure)
        // Still thrown, even for PREPARING — but by now the mint has had
        // TOKEN_BUDGET_MILLIS plus IN_FLIGHT_GRACE_MILLIS and is still not
        // done, so there is nothing left to wait for. Sending the request bare
        // is not the alternative: on an attested route the backend answers 403
        // without one, which buys a wasted round trip and a misleading
        // "forbidden" where failing here keeps the diagnosable reason. What
        // changes for PREPARING is everything downstream of the throw — the
        // copy, the analytics reason, and the absence of a Crashlytics report.
        throw appCheckUnavailable(failure)
    }

    // A 403 from the backend is an attestation (or origin) verdict on the
    // token this request carried — never on the account, which gets 401 — so
    // the recommended handling is to mint a fresh token and resend once. The
    // handler never ran (the check fires before routing), which is what makes
    // resending safe for POST and PATCH too. When the fresh token is refused
    // as well, or none could be minted, the failure is surfaced as what it is
    // — an App Check verdict — rather than as the generic "no permission" a
    // bare 403 would map to.
    on(Send) { request ->
        val call = proceed(request)
        val sentToken = request.headers[APP_CHECK_HEADER]
        if (sentToken == null || !isAppCheckRejection(call.response.status.value, sentToken)) {
            return@on call
        }
        val resend = shouldResendWithFreshAppCheckToken(
            statusCode = call.response.status.value,
            sentToken = sentToken,
            alreadyResent = request.attributes.contains(AppCheckResendKey),
        )
        if (!resend) throw rejected(call, request, outcome = "already_resent")

        val fresh = refresher.replacementFor(sentToken)
            ?: throw rejected(call, request, outcome = "resend_unavailable")
        logResend(request, "resend")
        val retried = HttpRequestBuilder().takeFromWithExecutionContext(request)
        retried.headers.remove(APP_CHECK_HEADER)
        retried.headers.append(APP_CHECK_HEADER, fresh)
        retried.attributes.put(AppCheckResendKey, Unit)
        val second = proceed(retried)
        if (isAppCheckRejection(second.response.status.value, fresh)) {
            throw rejected(second, retried, outcome = "resend_rejected")
        }
        second
    }
}

/**
 * The backend refused the App Check token and nothing more can be tried on
 * this request. The refused response is released first — nothing will read
 * it — and the failure travels as [AppCheckUnavailableException], so the
 * screens keep cached data on show and the copy names the verification
 * rather than a permission the user never lacked.
 */
private suspend fun rejected(
    call: HttpClientCall,
    request: HttpRequestBuilder,
    outcome: String,
): AppCheckUnavailableException {
    logResend(request, outcome)
    runCatching { call.response.discardRemaining() }
    return AppCheckUnavailableException(
        reason = AppCheckFailureReason.REJECTED,
        message = "App Check token rejected by the backend " +
            "(${AppCheckFailureReason.REJECTED.code}): $outcome",
        detail = outcome,
    )
}

/**
 * The exception a request fails with when no token could be attached.
 *
 * Keeps the platform error when the platform can fix it, so a sign-in screen
 * can hand it to Play's own fix-it dialog (`IntegrityRemediator`) instead of
 * only telling the user what went wrong.
 */
internal fun appCheckUnavailable(
    failure: AppCheckTokenResult.Failure,
): AppCheckUnavailableException = AppCheckUnavailableException(
    reason = failure.reason,
    message = "App Check token unavailable (${failure.reason.code}): ${failure.detail}",
    detail = failure.detail,
    cause = failure.remediableCause,
    isRemediable = failure.remediableCause != null,
)

/**
 * Reduce a token attempt to the failure the user will be told about.
 *
 * @param result what the provider returned, or `null` when the backstop fired
 *   first — the provider itself never returns null, so null is unambiguous.
 * @param waitedMillis how long the request actually waited for [result]. Only
 *   a fired backstop reads it, to tell a hang from a suspended process.
 */
internal fun appCheckFailureFor(
    result: AppCheckTokenResult?,
    waitedMillis: Long,
): AppCheckTokenResult.Failure {
    return when (result) {
        is AppCheckTokenResult.Failure -> result
        // Not a device problem and not a timeout: the mint is still running and
        // will cache its token. Named so the copy can say "not yet" and so the
        // analytics reason does not read as an error.
        AppCheckTokenResult.InFlight -> AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.PREPARING,
            detail = "fetch_in_flight",
        )
        // A Success carrying a blank token is a provider bug, not a device
        // problem, so it is not folded into any of the diagnosable reasons.
        is AppCheckTokenResult.Success -> AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.UNKNOWN,
            detail = "blank_token",
        )
        null -> backstopFailure(waitedMillis)
    }
}

/**
 * What a fired backstop means, given how long the request actually waited.
 *
 * On time, within [SUSPENDED_WAIT_SLACK_MILLIS], the provider failed to honour
 * its budget: the defect the backstop exists to catch, reported as
 * [AppCheckFailureReason.TIMEOUT]. Long past due, the wait was suspended along
 * with the process. The cached-apps freezer holds a backgrounded app and its
 * timers alike, and one production request on 2026-09-11 measured 382 974 ms
 * against a backstop of 8 500 ms. A hung provider cannot make a timer fire
 * late; only a process that was not running can, and the user spent none of
 * that wait in front of the app. The mint, the timer and the request all
 * resumed together, so the outcome is the same "not ready yet" as
 * [AppCheckTokenResult.InFlight]: [AppCheckFailureReason.PREPARING], which is
 * neither reported nor blamed on the device.
 */
private fun backstopFailure(waitedMillis: Long): AppCheckTokenResult.Failure {
    val lateByMillis = waitedMillis - BACKSTOP_MILLIS
    return if (lateByMillis >= SUSPENDED_WAIT_SLACK_MILLIS) {
        AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.PREPARING,
            detail = "backstop_suspended lateByMs=$lateByMillis",
        )
    } else {
        AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.TIMEOUT,
            detail = "backstopMs=$BACKSTOP_MILLIS",
        )
    }
}

private fun logMissingToken(
    request: HttpRequestBuilder,
    elapsedMillis: Long,
    failure: AppCheckTokenResult.Failure,
) {
    val message = "[app_check_diag] blocked_request method=${request.method.value} " +
        "path=${request.url.build().encodedPath} appCheckMs=$elapsedMillis " +
        "totalMs=${request.rustHubRequestElapsedMillis() ?: -1} " +
        "reason=${failure.reason.code} detail=${failure.detail}"
    Napier.w(tag = TAG, message = message)
    CrashReporter.log(message)
}

private fun logResend(request: HttpRequestBuilder, outcome: String) {
    val message = "[app_check_diag] token_rejected outcome=$outcome " +
        "method=${request.method.value} path=${request.url.build().encodedPath}"
    Napier.w(tag = TAG, message = message)
    CrashReporter.log(message)
}
