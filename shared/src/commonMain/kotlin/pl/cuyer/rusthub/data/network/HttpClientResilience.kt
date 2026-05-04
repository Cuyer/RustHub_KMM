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
// Lowered to fail fast on dead networks
private const val CONNECT_TIMEOUT_MILLIS = 10_000L
// 15 seconds is usually plenty for standard JSON payloads
private const val REQUEST_TIMEOUT_MILLIS = 10_000L
private const val SOCKET_TIMEOUT_MILLIS = 10_000L

private const val BASE_DELAY_MILLIS = 300L
private const val MAX_DELAY_MILLIS = 3_000L

internal fun HttpClientConfig<*>.installRustHubNetworkResilience() {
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

    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
        requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        socketTimeoutMillis = SOCKET_TIMEOUT_MILLIS
    }
}

internal fun shouldRetryResponse(method: HttpMethod, statusCode: Int): Boolean {
    if (method != HttpMethod.Get) return false
    return statusCode == 408 ||
        statusCode == 429 ||
        statusCode == 503 ||
        statusCode == 504 ||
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
