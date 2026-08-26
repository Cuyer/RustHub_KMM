package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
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
 * Upper bound on how long a request will wait for an App Check token.
 *
 * This runs in the request pipeline, which completes *before* [io.ktor.client.plugins.HttpTimeout]
 * installs its killer on the send pipeline — so without this nothing bounds it
 * at all, and the token wait is paid entirely on top of `requestTimeoutMillis`.
 * A production incident had a single Play Integrity mint hang for 32 s, and
 * every request queued behind it then spent its own full request timeout on the
 * wire: 61.7 s to fail one server-list load, against a configured 30 s.
 *
 * Giving up here is cheap. `FirebaseAppCheck.getAppCheckToken` hands every
 * concurrent caller the same in-flight `Task`, and abandoning our `await`
 * neither cancels that fetch nor discards its result — the SDK still caches the
 * token it eventually mints. So a request that times out here warms the token
 * for the next one, which is exactly what the incident logs show: the retry
 * five minutes later resolved App Check in 0 ms. That is why an expiry now
 * arrives as [AppCheckTokenResult.InFlight] rather than as a failure.
 *
 * Kept at 8 s rather than raised to cover a cold mint, which measured close to
 * it end to end (Play Integrity's middle leg alone: 7.3 s and 2.7 s on a Galaxy
 * A53). Raising it would put those seconds in front of the splash screen, since
 * `StartupViewModel.initialize` awaits its first request before it can pick a
 * start destination. The cold cost is absorbed by [AppCheckTokenProvider.warm]
 * at process start instead, which begins the mint seconds before the first
 * request asks for it — so this budget covers the tail of a chain, not all of
 * it.
 */
private const val TOKEN_BUDGET_MILLIS = 8_000L

/**
 * Slack on top of [TOKEN_BUDGET_MILLIS] before the pipeline stops waiting
 * regardless.
 *
 * The provider enforces [TOKEN_BUDGET_MILLIS] itself and reports what it found;
 * this exists only so a bug in that enforcement cannot hang the request
 * pipeline, which is the failure mode the 32 s incident above was made of. In
 * normal operation it never fires.
 */
private const val TOKEN_BUDGET_GRACE_MILLIS = 500L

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

val AppCheckPlugin = createClientPlugin("AppCheckPlugin", ::AppCheckPluginConfig) {
    val provider = pluginConfig.provider
    val bypassToken = pluginConfig.bypassToken?.takeIf { it.isNotBlank() }
    onRequest { request, _ ->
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
        val result = withTimeoutOrNull(TOKEN_BUDGET_MILLIS + TOKEN_BUDGET_GRACE_MILLIS) {
            provider.currentToken(TOKEN_BUDGET_MILLIS)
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

        val failure = appCheckFailureFor(result)
        request.recordRustHubAppCheckTiming(
            elapsedMillis = elapsedMillis,
            result = when (failure.reason) {
                AppCheckFailureReason.PREPARING -> APP_CHECK_RESULT_PREPARING
                AppCheckFailureReason.TIMEOUT -> APP_CHECK_RESULT_TIMEOUT
                else -> APP_CHECK_RESULT_MISSING
            },
        )
        logMissingToken(request, elapsedMillis, failure)
        // Still thrown, even for PREPARING: without the header the backend
        // answers 403, and ForbiddenResponsePlugin turns a 403 into a logout.
        // Sending the request bare would cost the user their session. What
        // changes for PREPARING is everything downstream of the throw — the
        // copy, the analytics reason, and the absence of a Crashlytics report.
        throw AppCheckUnavailableException(
            reason = failure.reason,
            message = "App Check token unavailable (${failure.reason.code}): ${failure.detail}",
        )
    }
}

/**
 * Reduce a token attempt to the failure the user will be told about.
 *
 * @param result what the provider returned, or `null` when the backstop fired
 *   first — the provider itself never returns null, so null is unambiguous.
 */
internal fun appCheckFailureFor(result: AppCheckTokenResult?): AppCheckTokenResult.Failure {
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
        null -> AppCheckTokenResult.Failure(
            reason = AppCheckFailureReason.TIMEOUT,
            detail = "backstopMs=${TOKEN_BUDGET_MILLIS + TOKEN_BUDGET_GRACE_MILLIS}",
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
