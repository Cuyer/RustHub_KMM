package pl.cuyer.rusthub.data.network

import io.github.aakira.napier.Napier
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.util.AttributeKey
import io.ktor.util.Attributes
import pl.cuyer.rusthub.util.CrashReporter
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal val RustHubRequestStartedAtKey = AttributeKey<TimeMark>("RustHubRequestStartedAt")
internal val RustHubAppCheckElapsedMillisKey = AttributeKey<Long>("RustHubAppCheckElapsedMillis")
internal val RustHubAppCheckResultKey = AttributeKey<String>("RustHubAppCheckResult")

internal const val APP_CHECK_RESULT_BYPASS = "bypass"

/**
 * The path is one the backend answers without verifying a token, so none was
 * asked for. Distinct from [APP_CHECK_RESULT_BYPASS], which is the
 * shared-secret escape hatch for benchmark builds: this one is normal
 * behaviour in every build, and costs no mint at all.
 */
internal const val APP_CHECK_RESULT_EXEMPT = "exempt"
internal const val APP_CHECK_RESULT_MISSING = "missing"

/**
 * The token budget expired with the mint still running. Distinct from
 * [APP_CHECK_RESULT_TIMEOUT] so the logs separate "slower than one request
 * would wait" from "gave up on a fetch that had already settled" — only the
 * second is a problem.
 */
internal const val APP_CHECK_RESULT_PREPARING = "preparing"
internal const val APP_CHECK_RESULT_TIMEOUT = "timeout"
internal const val APP_CHECK_RESULT_TOKEN = "token"

private const val TAG = "http_diag"

val HttpDiagnosticsPlugin = createClientPlugin("HttpDiagnosticsPlugin") {
    onRequest { request, _ ->
        if (request.attributes.getOrNull(RustHubRequestStartedAtKey) == null) {
            request.attributes.put(RustHubRequestStartedAtKey, TimeSource.Monotonic.markNow())
        }
    }

    on(Send) { request ->
        try {
            val call = proceed(request)
            logRustHubRequestTiming(
                method = call.request.method.value,
                path = call.request.url.encodedPath,
                statusCode = call.response.status.value,
                failure = null,
                attributes = call.request.attributes,
            )
            call
        } catch (throwable: Throwable) {
            logRustHubRequestTiming(
                method = request.method.value,
                path = request.url.build().encodedPath,
                statusCode = null,
                failure = throwable,
                attributes = request.attributes,
            )
            throw throwable
        }
    }
}

internal fun HttpRequestBuilder.recordRustHubAppCheckTiming(
    elapsedMillis: Long,
    result: String,
) {
    attributes.put(RustHubAppCheckElapsedMillisKey, elapsedMillis)
    attributes.put(RustHubAppCheckResultKey, result)
}

internal fun HttpRequestBuilder.rustHubRequestElapsedMillis(): Long? {
    return attributes.getOrNull(RustHubRequestStartedAtKey)
        ?.elapsedNow()
        ?.inWholeMilliseconds
}

private fun logRustHubRequestTiming(
    method: String,
    path: String,
    statusCode: Int?,
    failure: Throwable?,
    attributes: Attributes,
) {
    val totalMs = attributes.getOrNull(RustHubRequestStartedAtKey)
        ?.elapsedNow()
        ?.inWholeMilliseconds
    val appCheckMs = attributes.getOrNull(RustHubAppCheckElapsedMillisKey)
    val appCheckResult = attributes.getOrNull(RustHubAppCheckResultKey) ?: "unknown"
    val httpMs = if (totalMs != null && appCheckMs != null) {
        (totalMs - appCheckMs).coerceAtLeast(0L)
    } else {
        null
    }
    val outcome = if (statusCode != null) {
        "status=$statusCode"
    } else {
        "failure=${failure?.let { it::class.simpleName } ?: "unknown"}"
    }
    val message = "[http_diag] method=$method path=$path $outcome " +
        "totalMs=${totalMs ?: -1} appCheckMs=${appCheckMs ?: -1} " +
        "httpMs=${httpMs ?: -1} appCheck=$appCheckResult"

    if (failure == null) {
        Napier.d(tag = TAG, message = message)
    } else {
        Napier.w(tag = TAG, message = message, throwable = failure)
    }
    CrashReporter.log(message)
}
