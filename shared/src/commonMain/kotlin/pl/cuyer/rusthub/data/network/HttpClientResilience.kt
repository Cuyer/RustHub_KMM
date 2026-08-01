package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.utils.unwrapCancellationException
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import kotlin.random.Random

private const val MAX_RETRIES = 3

// A timeout means the attempt already burned its whole budget and produced
// nothing, so every retry costs another full REQUEST_TIMEOUT_MILLIS. One retry
// recovers a genuine blip; MAX_RETRIES of them just multiply an unreachable
// backend into minutes of spinner. Cheap failures (refused connection, reset
// socket) fail fast and keep the full retry budget.
private const val MAX_TIMEOUT_RETRIES = 1

private const val BASE_DELAY_MILLIS = 300L
private const val MAX_DELAY_MILLIS = 3_000L

// Per-attempt, not per-call: with timeouts now actually retryable (see
// shouldRetryException) a 30 s value made the worst case two minutes. 15 s is
// still far above the p99 for a healthy response, and a dead backend now
// surfaces in ~30 s across both attempts instead of 30 s for one.
private const val REQUEST_TIMEOUT_MILLIS = 15_000L
private const val CONNECT_TIMEOUT_MILLIS = 10_000L

// Inter-byte stall detector, deliberately below REQUEST_TIMEOUT_MILLIS: the
// API never legitimately goes silent for 10 s mid-response, so a stalled
// (lost-in-transit) response must fail fast enough for the GET retry to
// recover quietly. 10 s matches the pre-audit OkHttp engine default that was
// production-proven on Android; the request timeout stays the total-duration
// cap for slow-but-alive transfers.
private const val SOCKET_TIMEOUT_MILLIS = 10_000L

internal fun HttpClientConfig<*>.installRustHubNetworkResilience() {
    // HttpRequestRetry must be installed before HttpTimeout so the timeout is
    // scoped to each attempt rather than the whole call. Necessary but not
    // sufficient: the ordering only makes a retry *possible*, and matching the
    // exception correctly is what makes it happen — see shouldRetryException.
    install(HttpRequestRetry) {
        maxRetries = MAX_RETRIES
        retryIf { request, response ->
            shouldRetryResponse(request.method, response.status.value)
        }
        retryOnExceptionIf { request, cause ->
            shouldRetryException(request.method, cause, retryCount)
        }
        delayMillis(respectRetryAfterHeader = true) { retry ->
            fullJitterDelay(retry)
        }
    }
    // Without this plugin no request timeout exists at all and behavior
    // degrades to engine defaults (OkHttp 10 s, Darwin 60 s); explicit
    // values keep both platforms consistent.
    install(HttpTimeout) {
        requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
    }
}

internal fun shouldRetryResponse(method: HttpMethod, statusCode: Int): Boolean {
    if (method != HttpMethod.Get) return false
    return statusCode == 408 ||
        statusCode == 429 ||
        statusCode in 500..599
}

/**
 * @param retryCount which retry this would be, starting at 1 (Ktor's
 *   `HttpRetryShouldRetryContext.retryCount`).
 */
internal fun shouldRetryException(
    method: HttpMethod,
    cause: Throwable,
    retryCount: Int,
): Boolean {
    if (method != HttpMethod.Get) return false
    // HttpTimeout delivers a request timeout by cancelling the request job
    // (`executionContext.cancel(cause.message!!, cause)`), so what
    // HttpRequestRetry hands this predicate is a CancellationException wrapping
    // HttpRequestTimeoutException — it only unwraps inside its own
    // `retryOnTimeout()` helper, which this config does not use. Matching on
    // the raw cause therefore never retried a single timeout in production;
    // `[http_diag] failure=CancellationException` next to a Crashlytics
    // HttpRequestTimeoutException for the same call is the fingerprint.
    return when (cause.unwrapCancellationException()) {
        // Checked before IOException below: all three of these extend it.
        is HttpRequestTimeoutException,
        is ConnectTimeoutException,
        is SocketTimeoutException -> retryCount <= MAX_TIMEOUT_RETRIES

        is IOException -> true
        else -> false
    }
}

internal fun fullJitterDelay(retry: Int): Long {
    val exponentialCap = BASE_DELAY_MILLIS * (1L shl (retry - 1).coerceAtLeast(0))
    val cap = minOf(exponentialCap, MAX_DELAY_MILLIS)
    return if (cap <= 1L) cap else Random.nextLong(from = 0L, until = cap + 1L)
}
