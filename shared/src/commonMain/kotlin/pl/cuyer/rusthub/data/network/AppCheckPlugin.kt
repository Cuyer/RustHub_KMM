package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.CrashReporter
import kotlin.time.TimeSource

const val APP_CHECK_HEADER = "X-Firebase-AppCheck"
private const val TAG = "app_check_diag"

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
        val token = provider.currentToken()
        val elapsedMillis = tokenMark.elapsedNow().inWholeMilliseconds
        if (!token.isNullOrBlank()) {
            request.recordRustHubAppCheckTiming(
                elapsedMillis = elapsedMillis,
                result = APP_CHECK_RESULT_TOKEN,
            )
            request.headers.append(APP_CHECK_HEADER, token)
            return@onRequest
        }

        request.recordRustHubAppCheckTiming(
            elapsedMillis = elapsedMillis,
            result = APP_CHECK_RESULT_MISSING,
        )
        logMissingToken(request, elapsedMillis)
        throw NetworkUnavailableException("App Check token unavailable. Please try again.")
    }
}

private fun logMissingToken(
    request: HttpRequestBuilder,
    elapsedMillis: Long,
) {
    val message = "[app_check_diag] blocked_request method=${request.method.value} " +
        "path=${request.url.build().encodedPath} appCheckMs=$elapsedMillis " +
        "totalMs=${request.rustHubRequestElapsedMillis() ?: -1} reason=missing_token"
    Napier.w(tag = TAG, message = message)
    CrashReporter.log(message)
}
