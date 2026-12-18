package pl.cuyer.rusthub.presentation.features.electricity.editor

import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlin.test.assertNotNull
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.usecase.electricity.FakePlanDataSource
import pl.cuyer.rusthub.domain.usecase.electricity.FixedClock
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class ElectricityPlanAutosaverTest {

    private val source = FakePlanDataSource().apply {
        store(plan("p"))
        store(plan("q"))
    }

    private fun FakePlanDataSource.store(plan: ElectricityPlan) {
        plans[plan.id] = PlanDecodeResult.Decoded(plan) to false
    }

    private fun plan(id: String = "p", startHour: Double = 12.0) = ElectricityPlan(
        id = id,
        name = "Base",
        createdAtMs = 1,
        updatedAtMs = 1,
        startHour = startHour,
    )

    private fun TestScope.autosaver() = ElectricityPlanAutosaver(
        save = SaveElectricityPlanUseCase(source, FixedClock(500)),
        scope = backgroundScope,
    )

    private fun TestScope.collect(autosaver: ElectricityPlanAutosaver): List<AutosaveResult> {
        val results = mutableListOf<AutosaveResult>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            autosaver.results.collect { results += it }
        }
        return results
    }

    private fun written() = source.updateCalls.map { it.id to it.startHour }

    @Test
    fun `a scheduled plan is written once after 600 ms of quiet`() = runTest {
        val autosaver = autosaver()
        autosaver.schedule(plan(startHour = 6.0))
        advanceTimeBy(599)
        runCurrent()
        assertEquals(emptyList(), written())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("p" to 6.0), written())
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(listOf("p" to 6.0), written())
    }

    @Test
    fun `a newer schedule restarts the quiet time and wins`() = runTest {
        val autosaver = autosaver()
        autosaver.schedule(plan(startHour = 6.0))
        advanceTimeBy(400)
        runCurrent()
        autosaver.schedule(plan(startHour = 7.0))
        // 999 ms in: the first plan's quiet time is long over, the second's is not.
        advanceTimeBy(599)
        runCurrent()
        assertEquals(emptyList(), written())
        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("p" to 7.0), written())
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(listOf("p" to 7.0), written())
    }

    @Test
    fun `plans are held and written per id`() = runTest {
        val autosaver = autosaver()
        autosaver.schedule(plan("p", startHour = 6.0))
        autosaver.schedule(plan("q", startHour = 7.0))
        autosaver.flush("p")
        assertEquals(listOf("p" to 6.0), written())
        advanceTimeBy(600)
        runCurrent()
        assertEquals(listOf("p" to 6.0, "q" to 7.0), written())
    }

    @Test
    fun `flush writes at once and reports the result`() = runTest {
        val autosaver = autosaver()
        val results = collect(autosaver)
        autosaver.schedule(plan(startHour = 6.0))
        assertEquals(PlanWriteResult.SAVED, autosaver.flush("p"))
        assertEquals(listOf("p" to 6.0), written())
        assertEquals(listOf(AutosaveResult("p", PlanWriteResult.SAVED)), results)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(listOf("p" to 6.0), written())
    }

    @Test
    fun `flush with nothing pending is null`() = runTest {
        val autosaver = autosaver()
        assertNull(autosaver.flush("p"))
        autosaver.schedule(plan())
        autosaver.flush("p")
        assertNull(autosaver.flush("p"))
        assertEquals(1, source.updateCalls.size)
    }

    @Test
    fun `flushAsync writes at once from its own scope`() = runTest {
        val autosaver = autosaver()
        autosaver.schedule(plan(startHour = 6.0))
        autosaver.flushAsync("p")
        runCurrent()
        assertEquals(listOf("p" to 6.0), written())
    }

    @Test
    fun `discard drops the pending plan`() = runTest {
        val autosaver = autosaver()
        autosaver.schedule(plan(startHour = 6.0))
        autosaver.discard("p")
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(emptyList(), written())
        assertNull(autosaver.flush("p"))
    }

    @Test
    fun `a plan deleted meanwhile reports GONE on results`() = runTest {
        val autosaver = autosaver()
        val results = collect(autosaver)
        autosaver.schedule(plan(startHour = 6.0))
        source.plans.remove("p")
        advanceTimeBy(600)
        runCurrent()
        assertEquals(listOf(AutosaveResult("p", PlanWriteResult.GONE)), results)
        assertNull(source.stored("p"))
    }

    @Test
    fun `release writes the pending plan, frees it and asks for a sync`() = runTest {
        val guard = ElectricityPlanEditGuard()
        var released = 0
        val autosaver = ElectricityPlanAutosaver(
            save = SaveElectricityPlanUseCase(source, FixedClock(500), guard),
            scope = backgroundScope,
            guard = guard,
            onReleased = { released++ },
        )
        autosaver.open("p")
        assertTrue(guard.withLock { guard.isOpen("p") })
        autosaver.schedule(plan(startHour = 6.0))

        autosaver.release("p")
        runCurrent()

        assertEquals(listOf("p" to 6.0), written())
        assertFalse(guard.withLock { guard.isOpen("p") })
        assertEquals(1, released)
    }

    @Test
    fun `a discarding release writes nothing and asks for nothing`() = runTest {
        val guard = ElectricityPlanEditGuard()
        var released = 0
        val autosaver = ElectricityPlanAutosaver(
            save = SaveElectricityPlanUseCase(source, FixedClock(500), guard),
            scope = backgroundScope,
            guard = guard,
            onReleased = { released++ },
        )
        autosaver.open("p")
        autosaver.schedule(plan(startHour = 6.0))

        autosaver.release("p", discard = true)
        // Past the debounce too: the dropped plan's timer must find nothing to write.
        advanceTimeBy(1_000)
        runCurrent()

        assertTrue(written().isEmpty())
        assertFalse(guard.withLock { guard.isOpen("p") })
        assertEquals(0, released)
    }

    @Test
    fun `reopening a plan waits for the closing editor and starts without its redirect`() =
        runTest {
            val guard = ElectricityPlanEditGuard()
            val autosaver = ElectricityPlanAutosaver(
                save = SaveElectricityPlanUseCase(source, FixedClock(500), guard),
                scope = backgroundScope,
                guard = guard,
            )
            autosaver.open("p")
            guard.withLock { guard.redirect("p", "copy") }
            autosaver.schedule(plan(startHour = 6.0))

            autosaver.release("p")
            // The new editor opens before the closing one's release got to run.
            val reopened = async(start = CoroutineStart.UNDISPATCHED) { autosaver.open("p") }
            advanceUntilIdle()
            reopened.await()

            assertNotNull(source.stored("copy"))
            assertNull(guard.withLock { guard.copyIdFor("p") })
            assertTrue(guard.withLock { guard.isOpen("p") })
        }
}
