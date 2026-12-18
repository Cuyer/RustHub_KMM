package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import kotlin.test.Test
import kotlin.test.assertEquals

class RequestElectricityPlanSyncUseCaseTest {
    private val now = 1_000_000_000L
    private val scheduler = FakePlanSyncScheduler()

    private fun request(
        lastPullAtMs: Long,
        pending: Boolean,
        owner: String? = "me",
        account: String? = "me",
    ) = RequestElectricityPlanSyncUseCase(
        store = FakePlanSyncStore(
            PlanSyncCheckpoint(ownerId = owner, lastPullAtMs = lastPullAtMs),
            pending,
        ),
        scheduler = scheduler,
        clock = FixedClock(now),
        currentAccountId = { account },
    )

    @Test
    fun `pending changes sync right away`() = runTest {
        request(lastPullAtMs = now, pending = true)()

        assertEquals(1, scheduler.syncedNow)
    }

    @Test
    fun `a recent pull is not repeated`() = runTest {
        request(lastPullAtMs = now - 4 * 60_000, pending = false)()

        assertEquals(0, scheduler.syncedNow)
    }

    @Test
    fun `a new account syncs right away`() = runTest {
        request(lastPullAtMs = now, pending = false, owner = "guest", account = "full")()

        assertEquals(1, scheduler.syncedNow)
    }

    @Test
    fun `an unknown account forces nothing`() = runTest {
        request(lastPullAtMs = now, pending = false, owner = "guest", account = null)()

        assertEquals(0, scheduler.syncedNow)
    }

    @Test
    fun `a pull older than five minutes runs again`() = runTest {
        request(lastPullAtMs = now - 5 * 60_000, pending = false)()

        assertEquals(1, scheduler.syncedNow)
    }
}
