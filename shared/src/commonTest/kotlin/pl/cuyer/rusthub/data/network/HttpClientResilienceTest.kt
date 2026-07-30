package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.io.IOException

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
        assertTrue(shouldRetryException(HttpMethod.Get, IOException("offline")))
        assertTrue(
            shouldRetryException(
                HttpMethod.Get,
                HttpRequestTimeoutException("https://example.com", 1_000L)
            )
        )
        assertFalse(shouldRetryException(HttpMethod.Post, IOException("offline")))
        assertFalse(shouldRetryException(HttpMethod.Get, IllegalStateException("boom")))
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
