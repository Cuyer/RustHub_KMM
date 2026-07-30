package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClientConfig
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import kotlin.random.Random

private const val MAX_RETRIES = 3

private const val BASE_DELAY_MILLIS = 300L
private const val MAX_DELAY_MILLIS = 3_000L

private const val REQUEST_TIMEOUT_MILLIS = 30_000L
private const val CONNECT_TIMEOUT_MILLIS = 10_000L

// Inter-byte stall detector, deliberately below REQUEST_TIMEOUT_MILLIS: the
// API never legitimately goes silent for 10 s mid-response, so a stalled
// (lost-in-transit) response must fail fast enough for the GET retry to
// recover quietly. 10 s matches the pre-audit OkHttp engine default that was
// production-proven on Android; the request timeout stays the total-duration
// cap for slow-but-alive transfers.
private const val SOCKET_TIMEOUT_MILLIS = 10_000L

internal fun HttpClientConfig<*>.installRustHubNetworkResilience() {
    // HttpRequestRetry must be installed before HttpTimeout so that
    // per-attempt timeouts surface as retryable exceptions instead of
    // failing the whole call on the first slow attempt.
    install(HttpRequestRetry) {
        maxRetries = MAX_RETRIES
        retryIf { request, response ->
            shouldRetryResponse(request.method, response.status.value)
        }
        retryOnExceptionIf { request, cause ->
            shouldRetryException(request.method, cause)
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

internal fun shouldRetryException(method: HttpMethod, cause: Throwable): Boolean {
    if (method != HttpMethod.Get) return false
    return cause is IOException ||
        cause is ConnectTimeoutException ||
        cause is SocketTimeoutException ||
        cause is HttpRequestTimeoutException
}

internal fun fullJitterDelay(retry: Int): Long {
    val exponentialCap = BASE_DELAY_MILLIS * (1L shl (retry - 1).coerceAtLeast(0))
    val cap = minOf(exponentialCap, MAX_DELAY_MILLIS)
    return if (cap <= 1L) cap else Random.nextLong(from = 0L, until = cap + 1L)
}
