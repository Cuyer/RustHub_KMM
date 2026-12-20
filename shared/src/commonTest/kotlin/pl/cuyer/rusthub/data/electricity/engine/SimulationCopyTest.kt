package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.COPY_RIG_FPS
import pl.cuyer.rusthub.data.electricity.copyRig
import pl.cuyer.rusthub.data.electricity.copyRigActions
import pl.cuyer.rusthub.data.electricity.copyRigItems
import pl.cuyer.rusthub.data.electricity.copyRigSim
import pl.cuyer.rusthub.data.electricity.hundredElementsPlan
import pl.cuyer.rusthub.data.electricity.industrialCopyRig
import pl.cuyer.rusthub.data.electricity.radioAndPurifierRig
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A copy of a live run must run on exactly as the live run does (doc §8.11): a forecast runs a
 * copy instead of replaying the run from the start.
 */
class SimulationCopyTest {

    private class Copied(
        val copy: Simulation,
        val eventsAtCopy: Int,
        val samplesAtCopy: Int,
        val compareAt: Long,
    )

    /**
     * Runs [plan] live, copying it at each of [COPY_FRAMES]. Every run takes the same actions
     * at the same frames; one cycle after each copy, the copy and the live run must agree. A
     * second copy, run a cycle ahead on its own, must leave the live run as it was.
     */
    private fun assertCopiesRunOn(plan: ElectricityPlan, name: String) {
        val live = copyRigSim(plan)
        val copies = mutableListOf<Copied>()
        val compares = COPY_FRAMES.map { it + CYCLE }
        val points = (copyRigActions.map { it.first } + COPY_FRAMES + compares).distinct().sorted()
        for (point in points) {
            for (run in listOf(live) + copies.map { it.copy }) {
                if (point > run.frame) run.advanceFrames(point - run.frame)
            }
            copyRigActions.filter { it.first == point }.forEach { (_, action) ->
                live.act(action)
                copies.forEach { it.copy.act(action) }
            }
            if (point in COPY_FRAMES) {
                val before = live.snapshot()
                live.copy().advanceSeconds(live.clock.cycleSeconds)
                assertEquals(before, live.snapshot(), "$name: a copy moved the live run")
                copies += Copied(live.copy(), live.events.size, live.samples.size, point + CYCLE)
            }
            copies.filter { it.compareAt == point }.forEach { copied ->
                val at = "$name, copied at ${copied.compareAt - CYCLE}"
                assertEquals(live.frame, copied.copy.frame, at)
                assertEquals(live.snapshot(), copied.copy.snapshot(), at)
                assertEquals(live.events.drop(copied.eventsAtCopy), copied.copy.events, at)
                assertEquals(live.samples.drop(copied.samplesAtCopy), copied.copy.samples, at)
            }
        }
    }

    @Test
    fun `a copy runs on exactly as the live run, for every part`() {
        assertTrue(copyRigItems.size > 80, "only ${copyRigItems.size} items")
        for (item in copyRigItems) assertCopiesRunOn(copyRig(item), item.shortName)
    }

    @Test
    fun `a copy runs on exactly as the live run, with industrial parts`() {
        assertCopiesRunOn(industrialCopyRig(), "industrial")
    }

    @Test
    fun `a copy runs on exactly as the live run, with radio and a purifier`() {
        assertCopiesRunOn(radioAndPurifierRig(), "radio and purifier")
    }

    @Test
    fun `the performance plan's copy five cycles in runs on as the live run`() {
        val live = simOf(hundredElementsPlan())
        live.advanceSeconds(5 * live.clock.cycleSeconds)
        val events = live.events.size
        val samples = live.samples.size

        val copy = live.copy()
        live.advanceSeconds(live.clock.cycleSeconds)
        copy.advanceSeconds(copy.clock.cycleSeconds)

        assertEquals(live.snapshot(), copy.snapshot())
        assertEquals(live.events.drop(events), copy.events)
        assertEquals(live.samples.drop(samples), copy.samples)
    }

    @Test
    fun `running a copy leaves the live run untouched`() {
        val live = copyRigSim(radioAndPurifierRig())
        live.advanceSeconds(1234.5)
        val snapshot = live.snapshot()
        val events = live.events.toList()
        val samples = live.samples.toList()
        val frame = live.frame

        live.copy().apply {
            act(PlayerAction.Toggle("p0"))
            act(PlayerAction.SetRain(true))
            advanceSeconds(2 * clock.cycleSeconds)
        }

        assertEquals(frame, live.frame)
        assertEquals(snapshot, live.snapshot())
        assertEquals(events, live.events)
        assertEquals(samples, live.samples)
    }

    @Test
    fun `a copy has empty logs and the live run's frame`() {
        val live = copyRigSim(radioAndPurifierRig())
        live.act(PlayerAction.SetRain(true))
        live.advanceSeconds(997.0)

        val copy = live.copy()

        assertTrue(live.events.isNotEmpty() && live.samples.isNotEmpty())
        assertEquals(live.frame, copy.frame)
        assertEquals(live.gameSeconds, copy.gameSeconds)
        assertTrue(copy.raining)
        assertEquals(emptyList(), copy.events)
        assertEquals(emptyList(), copy.samples)
        assertEquals(emptyList(), copy.actions)
    }

    @Test
    fun `a copy keeps the part of a frame carried over`() {
        val live = copyRigSim(radioAndPurifierRig())
        live.advanceSeconds(0.6 / COPY_RIG_FPS)
        val copy = live.copy()

        live.advanceSeconds(0.6 / COPY_RIG_FPS)
        copy.advanceSeconds(0.6 / COPY_RIG_FPS)

        assertEquals(1, live.frame)
        assertEquals(live.frame, copy.frame)
    }

    private companion object {
        const val CYCLE = 3600L * COPY_RIG_FPS

        /**
         * The start, odd frames, and moments just after a toggle, a press, rain and pulse
         * edges, while timers run and targets lie knocked down.
         */
        val COPY_FRAMES: List<Long> = buildList {
            addAll(listOf(1L, 997L, 60_011L, 216_013L))
            for (actionSecond in listOf(120L, 180L, 240L, 300L, 1800L)) {
                for (after in listOf(7L, 31L, 61L, 311L, 1_801L)) {
                    add(actionSecond * COPY_RIG_FPS + after)
                }
            }
            for (edge in listOf(3L, 6L, 53L, 106L)) add(edge * COPY_RIG_FPS + 3)
        }.distinct().sorted()
    }
}
