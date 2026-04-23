package pl.cuyer.rusthub.data.network.util

import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import pl.cuyer.rusthub.domain.exception.TimeoutException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ApiExceptionMapperTest {
    @Test
    fun fromThrowableRethrowsCancellation() {
        assertFailsWith<CancellationException> {
            ApiExceptionMapper.fromThrowable(CancellationException("cancelled"))
        }
    }

    @Test
    fun fromThrowableRethrowsCoroutineTimeoutCancellation() {
        val timeout = assertFailsWith<TimeoutCancellationException> {
            runBlocking {
                withTimeout(1) {
                    delay(100)
                }
            }
        }

        assertFailsWith<TimeoutCancellationException> {
            ApiExceptionMapper.fromThrowable(timeout)
        }
    }

    @Test
    fun fromThrowableMapsKtorRequestTimeout() {
        val mapped = ApiExceptionMapper.fromThrowable(
            HttpRequestTimeoutException("https://example.com", 1_000L)
        )

        assertIs<TimeoutException>(mapped)
    }
}
