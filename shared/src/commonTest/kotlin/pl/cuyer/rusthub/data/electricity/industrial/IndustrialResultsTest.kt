package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.COPY_RIG_FPS
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.copyRigActions
import pl.cuyer.rusthub.data.electricity.copyRigSim
import pl.cuyer.rusthub.data.electricity.engine.ForecastRunner
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.industrialCopyRig
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.step
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle
import pl.cuyer.rusthub.domain.model.electricity.ConveyorReading
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.LimitForecast
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.LIMIT_REACHED
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** Doc §11.7. */
class IndustrialResultsTest {

    @Test
    fun `each move is one transfer record`() {
        val source = listOf(
            SlotStack(0, ORE, 1000),
            SlotStack(1, SULFUR_ORE, 1000),
            SlotStack(2, ORE, 1000),
        )
        val sim = simOf(boxToBox(source))
        val on = sim.untilOn()
        sim.untilMove()
        // The two Metal Ore stacks' moves to one box are one record.
        val at = (on + 300) / 60.0
        assertEquals(
            listOf(
                ItemTransfer(at, "cv", "a", "b", ORE, 256),
                ItemTransfer(at, "cv", "a", "b", SULFUR_ORE, 128),
            ),
            sim.transfers,
        )
        sim.advanceSeconds(60.0)
        for (item in listOf(ORE, SULFUR_ORE)) {
            val logged = sim.transfers.filter { it.item == item }.sumOf { it.amount }
            assertEquals(sim.amount("b", item), logged, item)
        }
        assertEquals(2000, sim.amount("a") + sim.amount("b"))
    }

    @Test
    fun `a container that fills logs full and one that empties logs empty`() {
        val stones = (0 until 17).map { SlotStack(it, STONES, 1000) }
        val sim = simOf(boxToBox(listOf(SlotStack(0, ORE, 128)), destinationContents = stones))
        sim.untilMove()
        val at = sim.transfers.single().gameSeconds
        assertEquals(
            listOf(SimulationEvent(at, "a", EMPTY), SimulationEvent(at, "b", FULL)),
            sim.events.filter { it.type == EMPTY || it.type == FULL },
        )
        sim.advanceSeconds(60.0)
        assertEquals(2, sim.events.count { it.type == EMPTY || it.type == FULL })
    }

    @Test
    fun `max in destination logs limit reached once until a move happens again`() {
        val plan = boxToBox(listOf(SlotStack(0, ORE, 1000)), LIMITED) {
            add(industrialConveyor, "cv2", ElementSettings(switchedOn = false))
            add(woodBox, "c")
            wire("src", "Power Out B", "cv2", "Power In")
            wire("b", "Industrial Out", "cv2", "Industrial Input")
            wire("cv2", "Industrial Output", "c", "Industrial In")
        }
        val sim = simOf(plan)
        val first = sim.untilEvent(LIMIT_REACHED)
        assertEquals(SimulationEvent(first.gameSeconds, "cv", LIMIT_REACHED, "b", 0), first)
        assertEquals(300, sim.amount("b"))
        sim.advanceSeconds(60.0)
        assertEquals(1, sim.events.count { it.type == LIMIT_REACHED })

        // The second conveyor takes 128 from "b"; the first fills it to 300 again.
        sim.act(PlayerAction.Toggle("cv2"))
        sim.stepUntil { sim.amount("c") > 0 }
        sim.act(PlayerAction.Toggle("cv2"))
        assertEquals(172, sim.amount("b"))
        val second = sim.untilEvent(LIMIT_REACHED)
        assertEquals(SimulationEvent(second.gameSeconds, "cv", LIMIT_REACHED, "b", 0), second)
        assertEquals(300, sim.amount("b"))
        val refill = sim.transfers.filter { it.conveyorId == "cv" }.last()
        assertTrue(refill.gameSeconds in first.gameSeconds..second.gameSeconds)
        assertEquals(2, sim.events.count { it.type == LIMIT_REACHED })
    }

    @Test
    fun `a container reading carries its contents and fill`() {
        val source = listOf(SlotStack(0, ORE, 1000), SlotStack(3, WOOD, 500))
        val sim = simOf(boxToBox(source))
        val before = sim.snapshot().elements
        assertEquals(source, before.getValue("a").contents)
        // Two of the box's 18 slots.
        assertEquals(11, before.getValue("a").levelPercent)
        assertEquals(emptyList(), before.getValue("b").contents)
        assertEquals(0, before.getValue("b").levelPercent)
        assertNull(before.getValue("cv").contents)
        assertNull(before.getValue("src").contents)
        assertNull(before.getValue("a").conveyor)

        sim.untilMove()
        val after = sim.snapshot().elements
        assertEquals(
            listOf(SlotStack(0, ORE, 872), SlotStack(3, WOOD, 372)),
            after.getValue("a").contents,
        )
        assertEquals(
            listOf(SlotStack(0, ORE, 128), SlotStack(1, WOOD, 128)),
            after.getValue("b").contents,
        )
        assertEquals(11, after.getValue("b").levelPercent)
    }

    @Test
    fun `a conveyor reading says what it moved last run or why it is idle`() {
        val ore = listOf(SlotStack(0, ORE, 1000))

        val moving = simOf(boxToBox(ore + SlotStack(1, SULFUR_ORE, 1000)))
        moving.untilOn()
        assertEquals(ConveyorReading(emptyList(), null), moving.reading())
        moving.step(300)
        val moved = listOf(ItemAmount(ORE, 128), ItemAmount(SULFUR_ORE, 128))
        assertEquals(ConveyorReading(moved, null), moving.reading())
        moving.act(PlayerAction.Toggle("cv"))
        assertEquals(ConveyorReading(emptyList(), ConveyorIdle.OFF), moving.reading())

        assertIdle(ConveyorIdle.NO_POWER, boxToBox(ore, powered = false))
        assertIdle(ConveyorIdle.OFF, boxToBox(ore, startOn = false))
        assertIdle(ConveyorIdle.NO_SOURCE, conveyorTo(hasSource = false, hasDestination = true))
        // With neither pipe, the source is missing first.
        assertIdle(ConveyorIdle.NO_SOURCE, conveyorTo(hasSource = false, hasDestination = false))
        val noDestination = conveyorTo(hasSource = true, hasDestination = false)
        assertIdle(ConveyorIdle.NO_DESTINATION, noDestination)
        val oreOnly = ConveyorSettings(filters = listOf(ConveyorFilter(ORE)))
        assertIdle(ConveyorIdle.NOTHING_MATCHES, boxToBox(listOf(SlotStack(0, STONES, 9)), oreOnly))
        assertIdle(ConveyorIdle.NOTHING_MATCHES, boxToBox(emptyList()))
        val stones = (0 until 18).map { SlotStack(it, STONES, 1000) }
        assertIdle(ConveyorIdle.DESTINATION_FULL, boxToBox(ore, destinationContents = stones))
        // A furnace that refuses what passes has no room for it either.
        val refused = boxToBox(listOf(SlotStack(0, STONES, 9)), destination = furnace)
        assertIdle(ConveyorIdle.DESTINATION_FULL, refused)

        val limit = simOf(boxToBox(ore, LIMITED))
        limit.untilEvent(LIMIT_REACHED)
        assertEquals(ConveyorReading(emptyList(), ConveyorIdle.LIMIT_REACHED), limit.reading())
    }

    @Test
    fun `the forecast records when containers empty or fill and when each max is reached`() {
        val stones = (0 until 17).map { SlotStack(it, STONES, 1000) }
        val plan = PlanBuilder().apply {
            add(genericSource, "src")
            chain(1, listOf(SlotStack(0, ORE, 128)), ConveyorSettings(), stones)
            chain(2, listOf(SlotStack(0, ORE, 1000)), LIMITED, emptyList())
            wire("src", "Power Out A", "cv1", "Power In")
            wire("src", "Power Out B", "cv2", "Power In")
        }.build()
        val live = simOf(plan)

        val forecast = ForecastRunner.forecast(live)
        live.advanceSeconds(live.clock.cycleSeconds)

        fun at(id: String, type: SimulationEventType) = live.events.single {
            it.elementId == id && it.type == type
        }.gameSeconds
        val storages = forecast.storages.associateBy { it.elementId }
        assertEquals(setOf("a1", "b1", "a2", "b2"), storages.keys)
        assertEquals(at("a1", EMPTY), storages.getValue("a1").emptyAtSeconds)
        assertEquals(at("b1", FULL), storages.getValue("b1").fullAtSeconds)
        // 700 Metal Ore stay in "a2", and one slot of "b2" holds the 300.
        assertNull(storages.getValue("a2").emptyAtSeconds)
        assertNull(storages.getValue("b2").fullAtSeconds)
        assertEquals(
            listOf(LimitForecast("cv2", "b2", 0, at("cv2", LIMIT_REACHED))),
            forecast.limits,
        )
    }

    @Test
    fun `a buffer that holds a stack back is no reached max`() {
        val settings = ConveyorSettings(
            filters = listOf(
                ConveyorFilter(ORE),
                ConveyorFilter(SULFUR_ORE, maxInDestination = 1000, buffer = 300),
            ),
        )
        val source = listOf(SlotStack(0, ORE, 1000), SlotStack(1, SULFUR_ORE, 100))
        val sim = simOf(boxToBox(source, settings))
        val forecast = ForecastRunner.forecast(sim)

        sim.untilOn()
        sim.untilMove()
        assertEquals(128, sim.amount("b", ORE))
        assertEquals(0, sim.amount("b", SULFUR_ORE))
        sim.advanceSeconds(60.0)
        assertTrue(sim.events.none { it.type == LIMIT_REACHED })
        assertEquals(emptyList(), forecast.limits)
    }

    @Test
    fun `a replay after a day equals the live run`() {
        val plan = industrialCopyRig()
        val live = copyRigSim(plan)
        val replayed = live.copy()
        val eventsAtCopy = live.events.size
        val end = live.frame + (live.clock.cycleSeconds * COPY_RIG_FPS).toLong()
        for ((frame, action) in copyRigActions.filter { it.first <= end }) {
            if (frame > live.frame) live.advanceFrames(frame - live.frame)
            live.act(action)
        }
        live.advanceFrames(end - live.frame)
        replayed.replay(live.actions, live.frame)

        val containers = plan.elements.map { it.id }.filter {
            live.entity(it) is IndustrialStorageAdaptor
        }
        assertEquals(5, containers.size)
        val liveElements = live.snapshot().elements
        val replayedElements = replayed.snapshot().elements
        for (id in containers) {
            assertEquals(liveElements.getValue(id).contents, replayedElements.getValue(id).contents)
        }
        assertEquals(live.snapshot(), replayed.snapshot())
        assertEquals(live.transfers, replayed.transfers)
        assertEquals(live.events.drop(eventsAtCopy), replayed.events)
        assertTrue(live.transfers.size > 100, "only ${live.transfers.size} transfers")
    }

    /** Checks [plan]'s conveyor "cv" 15 s in: after its first run, if it runs at all. */
    private fun assertIdle(idle: ConveyorIdle, plan: ElectricityPlan) {
        val sim = simOf(plan)
        sim.advanceSeconds(15.0)
        assertEquals(ConveyorReading(emptyList(), idle), sim.reading(), idle.name)
    }

    /** A powered conveyor "cv" with or without box "a" behind it and box "b" after it. */
    private fun conveyorTo(hasSource: Boolean, hasDestination: Boolean): ElectricityPlan =
        PlanBuilder().apply {
            add(genericSource, "src")
            add(woodBox, "a", ElementSettings(contents = listOf(SlotStack(0, ORE, 1000))))
            add(industrialConveyor, "cv", ElementSettings(switchedOn = true))
            add(woodBox, "b")
            wire("src", "Power Out A", "cv", "Power In")
            if (hasSource) wire("a", "Industrial Out", "cv", "Industrial Input")
            if (hasDestination) wire("cv", "Industrial Output", "b", "Industrial In")
        }.build()

    /** Box "a[n]" → conveyor "cv[n]" → box "b[n]", the conveyor set to start on. */
    private fun PlanBuilder.chain(
        n: Int,
        source: List<SlotStack>,
        settings: ConveyorSettings,
        destination: List<SlotStack>,
    ) {
        add(woodBox, "a$n", ElementSettings(contents = source))
        add(industrialConveyor, "cv$n", ElementSettings(switchedOn = true, conveyor = settings))
        add(woodBox, "b$n", ElementSettings(contents = destination))
        wire("a$n", "Industrial Out", "cv$n", "Industrial Input")
        wire("cv$n", "Industrial Output", "b$n", "Industrial In")
    }

    private fun Simulation.reading(): ConveyorReading? = snapshot().elements.getValue("cv").conveyor

    /** Steps to the next event of [type]; returns it. */
    private fun Simulation.untilEvent(type: SimulationEventType): SimulationEvent {
        val before = events.count { it.type == type }
        stepUntil { events.count { it.type == type } > before }
        return events.last { it.type == type }
    }

    private fun Simulation.stepUntil(done: () -> Boolean) {
        repeat(STEP_LIMIT) {
            stepFrame()
            if (done()) return
        }
        fail("not reached in $STEP_LIMIT frames")
    }

    private companion object {
        const val STEP_LIMIT = 6_000

        /** Metal Ore only, at most 300 in the destination. */
        val LIMITED = ConveyorSettings(
            filters = listOf(ConveyorFilter(ORE, maxInDestination = 300)),
        )
    }
}
