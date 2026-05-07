package pl.cuyer.rusthub.util

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.repository.notification.MessagingTokenRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessagingTokenRegistrationTest {
    @Test
    fun successfulRegistrationSchedulesPeriodicRefresh() = runBlocking {
        val repository = FakeMessagingTokenRepository(registered = true)
        val scheduler = FakeMessagingTokenScheduler()

        val registered = registerFetchedMessagingToken("fcm-token", repository, scheduler)

        assertTrue(registered)
        assertEquals(listOf("fcm-token"), repository.tokens)
        assertEquals(1, scheduler.periodicSchedules)
        assertEquals(0, scheduler.retrySchedules)
    }

    @Test
    fun failedRegistrationSchedulesImmediateRetry() = runBlocking {
        val repository = FakeMessagingTokenRepository(registered = false)
        val scheduler = FakeMessagingTokenScheduler()

        val registered = registerFetchedMessagingToken("fcm-token", repository, scheduler)

        assertFalse(registered)
        assertEquals(listOf("fcm-token"), repository.tokens)
        assertEquals(0, scheduler.periodicSchedules)
        assertEquals(1, scheduler.retrySchedules)
    }

    private class FakeMessagingTokenRepository(
        private val registered: Boolean,
    ) : MessagingTokenRepository {
        val tokens = mutableListOf<String>()

        override suspend fun registerToken(token: String): Boolean {
            tokens += token
            return registered
        }
    }

    private class FakeMessagingTokenScheduler : MessagingTokenRegistrationScheduler {
        var periodicSchedules = 0
        var retrySchedules = 0

        override fun schedule() {
            periodicSchedules += 1
        }

        override fun scheduleRetry() {
            retrySchedules += 1
        }
    }
}
