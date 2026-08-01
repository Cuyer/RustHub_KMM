package pl.cuyer.rusthub.util

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessagingRegistrationTest {
    @Test
    fun successfulRegistrationSchedulesPeriodicRefresh() = runBlocking {
        val repository = FakeMessagingRegistrationRepository(registered = true)
        val scheduler = FakeMessagingTokenScheduler()

        val registered = registerFetchedInstallationId("fid-abc123", repository, scheduler)

        assertTrue(registered)
        assertEquals(listOf("fid-abc123"), repository.installationIds)
        assertEquals(1, scheduler.periodicSchedules)
        assertEquals(0, scheduler.retrySchedules)
    }

    @Test
    fun failedRegistrationSchedulesImmediateRetry() = runBlocking {
        val repository = FakeMessagingRegistrationRepository(registered = false)
        val scheduler = FakeMessagingTokenScheduler()

        val registered = registerFetchedInstallationId("fid-abc123", repository, scheduler)

        assertFalse(registered)
        assertEquals(listOf("fid-abc123"), repository.installationIds)
        assertEquals(0, scheduler.periodicSchedules)
        assertEquals(1, scheduler.retrySchedules)
    }

    private class FakeMessagingRegistrationRepository(
        private val registered: Boolean,
    ) : MessagingRegistrationRepository {
        val installationIds = mutableListOf<String>()

        override suspend fun registerInstallation(installationId: String): Boolean {
            installationIds += installationId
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
