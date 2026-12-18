package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint
import kotlin.test.Test
import kotlin.test.assertEquals

class RequestElectricityPlanSyncUseCaseTest {
    private val now = 1_000_000_000L
    private val scheduler = FakePlanSyncScheduler()

    private fun request(lastPullAtMs: Long, pending: Boolean) = RequestElectricityPlanSyncUseCase(
        store = FakePlanSyncStore(PlanSyncCheckpoint(lastPullAtMs = lastPullAtMs), pending),
        scheduler = scheduler,
        clock = FixedClock(now),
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
    fun `a pull older than five minutes runs again`() = runTest {
        request(lastPullAtMs = now - 5 * 60_000, pending = false)()

        assertEquals(1, scheduler.syncedNow)
    }
}
