package pl.cuyer.rusthub.data.network

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpMethod
import kotlinx.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private fun requestTimeout() = HttpRequestTimeoutException("https://example.com", 1_000L)

/**
 * How Ktor actually delivers a request timeout: `HttpTimeout` cancels the
 * request job with the timeout as the cancellation *cause*, so
 * `HttpRequestRetry` sees the wrapper, never the [HttpRequestTimeoutException]
 * itself.
 */
private fun cancelledBy(cause: Throwable) =
    CancellationException(cause.message, cause)

class HttpClientResilienceTest {
    @Test
    fun retriesOnlyGetResponsesThatAreRetryable() {
        assertTrue(shouldRetryResponse(HttpMethod.Get, 408))
        assertTrue(shouldRetryResponse(HttpMethod.Get, 429))
        assertTrue(shouldRetryResponse(HttpMethod.Get, 503))
        assertTrue(shouldRetryResponse(HttpMethod.Get, 500))
        assertFalse(shouldRetryResponse(HttpMethod.Get, 404))
        assertFalse(shouldRetryResponse(HttpMethod.Post, 503))
    }

    @Test
    fun retriesOnlyGetExceptionsThatAreRetryable() {
        assertTrue(shouldRetryException(HttpMethod.Get, IOException("offline"), retryCount = 1))
        assertTrue(shouldRetryException(HttpMethod.Get, requestTimeout(), retryCount = 1))
        assertFalse(shouldRetryException(HttpMethod.Post, IOException("offline"), retryCount = 1))
        assertFalse(
            shouldRetryException(HttpMethod.Get, IllegalStateException("boom"), retryCount = 1)
        )
    }

    @Test
    fun retriesTimeoutsDeliveredAsCancellation() {
        // The shape Ktor actually produces. Matching on the raw cause here
        // silently disabled every timeout retry in production.
        assertTrue(
            shouldRetryException(HttpMethod.Get, cancelledBy(requestTimeout()), retryCount = 1)
        )
        assertTrue(
            shouldRetryException(
                HttpMethod.Get,
                cancelledBy(ConnectTimeoutException("connect timed out")),
                retryCount = 1
            )
        )
    }

    @Test
    fun plainCancellationIsNotRetried() {
        // A caller navigating away must not be mistaken for a network failure.
        assertFalse(
            shouldRetryException(HttpMethod.Get, CancellationException("scope closed"), retryCount = 1)
        )
    }

    @Test
    fun timeoutsGetOneRetryButCheapFailuresGetTheFullBudget() {
        assertTrue(shouldRetryException(HttpMethod.Get, requestTimeout(), retryCount = 1))
        assertFalse(shouldRetryException(HttpMethod.Get, requestTimeout(), retryCount = 2))
        assertFalse(
            shouldRetryException(HttpMethod.Get, cancelledBy(requestTimeout()), retryCount = 2)
        )
        assertTrue(shouldRetryException(HttpMethod.Get, IOException("reset"), retryCount = 3))
    }

    @Test
    fun jitterDelayStaysWithinConfiguredCap() {
        repeat(10) {
            val retry1 = fullJitterDelay(retry = 1)
            val retry4 = fullJitterDelay(retry = 4)
            assertTrue(retry1 in 0L..300L)
            assertTrue(retry4 in 0L..2_400L)
        }
    }
}
