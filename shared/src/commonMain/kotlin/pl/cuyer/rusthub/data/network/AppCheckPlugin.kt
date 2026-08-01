package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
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
 * five minutes later resolved App Check in 0 ms.
 */
private const val TOKEN_TIMEOUT_MILLIS = 8_000L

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
        // `currentToken()` returning null and the wait being abandoned are
        // different failures worth telling apart in the logs, so the provider's
        // own null is flattened to a blank string and null is reserved for
        // "the budget ran out".
        val fetched = withTimeoutOrNull(TOKEN_TIMEOUT_MILLIS) {
            provider.currentToken() ?: ""
        }
        val elapsedMillis = tokenMark.elapsedNow().inWholeMilliseconds
        val token = fetched?.takeIf { it.isNotBlank() }
        if (token != null) {
            request.recordRustHubAppCheckTiming(
                elapsedMillis = elapsedMillis,
                result = APP_CHECK_RESULT_TOKEN,
            )
            request.headers.append(APP_CHECK_HEADER, token)
            return@onRequest
        }

        val timedOut = fetched == null
        request.recordRustHubAppCheckTiming(
            elapsedMillis = elapsedMillis,
            result = if (timedOut) APP_CHECK_RESULT_TIMEOUT else APP_CHECK_RESULT_MISSING,
        )
        logMissingToken(request, elapsedMillis, timedOut)
        throw NetworkUnavailableException("App Check token unavailable. Please try again.")
    }
}

private fun logMissingToken(
    request: HttpRequestBuilder,
    elapsedMillis: Long,
    timedOut: Boolean,
) {
    val reason = if (timedOut) "token_timeout budgetMs=$TOKEN_TIMEOUT_MILLIS" else "missing_token"
    val message = "[app_check_diag] blocked_request method=${request.method.value} " +
        "path=${request.url.build().encodedPath} appCheckMs=$elapsedMillis " +
        "totalMs=${request.rustHubRequestElapsedMillis() ?: -1} reason=$reason"
    Napier.w(tag = TAG, message = message)
    CrashReporter.log(message)
}
