package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricFurnaceContainer as electricFurnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.largeFurnace
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.engine.ForecastRunner
import pl.cuyer.rusthub.domain.model.electricity.OvenOut
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.assertNull
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType

/** BaseOven.Cook as the game runs it (doc §11.9). */
class OvenTest {

    private fun oven(
        contents: List<SlotStack>,
        part: ElectricityComponent = furnace,
        lit: Boolean = true,
    ) = simOf(
        PlanBuilder().apply {
            add(part, "f", ElementSettings(contents = contents, switchedOn = lit))
        }.build(),
    )

    private fun Simulation.adaptor() = entity("f") as IndustrialStorageAdaptor

    private fun Simulation.held(item: String) =
        adaptor().container.let { it.totalAmount(item, 0 until it.capacity) }

    private fun Simulation.logged(type: SimulationEventType) =
        takeEvents().any { it.type == type && it.elementId == "f" }

    @Test
    fun `a lit furnace smelts metal ore at one per ten seconds, burning a wood every two`() {
        val sim = oven(listOf(SlotStack(0, "wood", 100), SlotStack(1, "metal.ore", 100)))

        sim.advanceSeconds(100.0)

        assertEquals(10, sim.held("metal.fragments"))
        assertEquals(90, sim.held("metal.ore"))
        assertEquals(50, sim.held("wood"))
    }

    @Test
    fun `two ore stacks share the furnace's speed`() {
        val sim = oven(
            listOf(
                SlotStack(0, "wood", 100),
                SlotStack(1, "metal.ore", 100),
                SlotStack(2, "metal.ore", 100),
            ),
        )

        sim.advanceSeconds(100.0)

        assertEquals(10, sim.held("metal.fragments"))
        assertEquals(190, sim.held("metal.ore"))
    }

    @Test
    fun `a large furnace smelts five times as fast on the same wood`() {
        val sim = oven(
            listOf(SlotStack(0, "wood", 100), SlotStack(2, "metal.ore", 100)),
            part = largeFurnace,
        )

        sim.advanceSeconds(100.0)

        assertEquals(50, sim.held("metal.fragments"))
        assertEquals(50, sim.held("wood"))
    }

    @Test
    fun `charcoal comes out at three per four wood`() {
        val sim = oven(listOf(SlotStack(0, "wood", 100), SlotStack(1, "sulfur.ore", 100)))

        sim.advanceSeconds(40.0)

        assertEquals(20, 100 - sim.held("wood"))
        assertEquals(15, sim.held("charcoal"))
        assertEquals(8, sim.held("sulfur"))
    }

    @Test
    fun `a furnace out of wood goes out and stays out`() {
        val sim = oven(listOf(SlotStack(0, "wood", 3), SlotStack(1, "sulfur.ore", 100)))

        sim.advanceSeconds(60.0)

        assertEquals(1, sim.held("sulfur"))
        assertFalse(sim.adaptor().ovenOn)
        assertTrue(sim.logged(SimulationEventType.OUT_OF_FUEL))
    }

    @Test
    fun `a full furnace goes out and loses the product`() {
        val sim = oven(
            listOf(
                SlotStack(0, "wood", 100),
                SlotStack(1, "sulfur.ore", 100),
                SlotStack(3, "charcoal", 1000),
                SlotStack(4, "charcoal", 1000),
                SlotStack(5, "charcoal", 1000),
            ),
        )

        sim.advanceSeconds(60.0)

        assertFalse(sim.adaptor().ovenOn)
        assertEquals(0, sim.held("sulfur"))
        assertTrue(sim.logged(SimulationEventType.OVEN_FULL))
    }

    @Test
    fun `a lit furnace lights when its first wood arrives by conveyor`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(genericSource, "s")
                add(
                    woodBox,
                    "b",
                    ElementSettings(
                        contents = listOf(
                            SlotStack(0, "wood", 100),
                            SlotStack(1, "sulfur.ore", 100),
                        ),
                    ),
                )
                add(industrialConveyor, "cv", ElementSettings(switchedOn = true))
                add(furnace, "f", ElementSettings(switchedOn = true))
                wire("s", "Power Out A", "cv", "Power In")
                wire("b", "Industrial Out", "cv", "Industrial Input")
                wire("cv", "Industrial Output", "f", "Industrial In")
            }.build(),
        )

        sim.advanceSeconds(60.0)

        assertTrue(sim.adaptor().ovenOn)
        assertTrue(sim.held("sulfur") > 0)
    }

    @Test
    fun `a battery drains for the electric furnace it powers, and never for a box`() {
        fun battery(part: ElectricityComponent) = simOf(
            PlanBuilder().apply {
                add(
                    electricBatteryRechargableSmall,
                    "b",
                    ElementSettings(startLevelPercent = 100),
                )
                add(part, "f", ElementSettings(contents = listOf(SlotStack(0, "metal.ore", 100))))
                wire("b", "Power Output", "f", "Power In")
            }.build(),
        )
        val furnace = battery(electricFurnace)
        val box = battery(woodBox)

        furnace.advanceSeconds(600.0)
        box.advanceSeconds(600.0)

        assertTrue(furnace.held("metal.fragments") > 0)
        val drained = furnace.snapshot().elements.getValue("b").levelPercent!!
        val kept = box.snapshot().elements.getValue("b").levelPercent!!
        assertTrue(drained < kept, "furnace $drained box $kept")
        assertEquals(100, kept)
    }

    @Test
    fun `a burning furnace reads on, and off once it goes out`() {
        val sim = oven(listOf(SlotStack(0, "wood", 3), SlotStack(1, "sulfur.ore", 100)))

        sim.advanceSeconds(4.0)
        assertTrue(sim.snapshot().elements.getValue("f").on)

        sim.advanceSeconds(56.0)
        assertFalse(sim.snapshot().elements.getValue("f").on)
    }

    @Test
    fun `a full electric furnace pauses, keeps its ore and goes on when a stack leaves`() {
        val charcoal = (2..4).map { SlotStack(it, "charcoal", 1000) }
        val sim = simOf(
            PlanBuilder().apply {
                add(genericSource, "s")
                add(electricSplitter, "sp")
                add(
                    electricFurnace,
                    "f",
                    ElementSettings(contents = listOf(SlotStack(0, "metal.ore", 100)) + charcoal),
                )
                add(industrialConveyor, "cv", ElementSettings(switchedOn = false))
                add(woodBox, "b")
                wire("s", "Power Out A", "sp", "Power In")
                wire("sp", "Power Out 1", "f", "Power In")
                wire("sp", "Power Out 2", "cv", "Power In")
                wire("f", "Industrial Out", "cv", "Industrial Input")
                wire("cv", "Industrial Output", "b", "Industrial In")
            }.build(),
        )

        sim.advanceSeconds(60.0)
        // The first fragment found no room and is lost, as the game drops it; then it waits.
        assertEquals(99, sim.held("metal.ore"))
        assertTrue(sim.adaptor().ovenOn)
        assertFalse(sim.takeEvents().any { it.type == SimulationEventType.OVEN_FULL })

        sim.act(PlayerAction.Toggle("cv"))
        sim.advanceSeconds(60.0)
        val box = (sim.entity("b") as IndustrialStorageAdaptor).container
        assertTrue(sim.held("metal.fragments") + box.totalAmount("metal.fragments", 0 until 18) > 0)
    }

    @Test
    fun `a working furnace is never logged full, and the forecast says when its wood runs out`() {
        val sim = oven(
            listOf(
                SlotStack(0, "wood", 30),
                SlotStack(1, "metal.ore", 100),
                SlotStack(2, "sulfur.ore", 100),
                SlotStack(3, "charcoal", 1),
                SlotStack(4, "metal.fragments", 1),
            ),
        )

        val forecast = ForecastRunner.forecast(sim)
        sim.advanceSeconds(120.0)

        assertFalse(sim.takeEvents().any { it.type == SimulationEventType.FULL })
        val furnace = forecast.storages.single { it.elementId == "f" }
        // 30 wood burn for 60 s; the next cook, half a second on, finds none.
        assertEquals(OvenOut(60.5, full = false), furnace.wentOut)
        assertNull(furnace.fullAtSeconds)
    }

    @Test
    fun `an electric furnace on 2 rW stays cold`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(genericSource, "s")
                add(electricalBranch, "br", ElementSettings(branchAmount = 2))
                add(
                    electricFurnace,
                    "f",
                    ElementSettings(contents = listOf(SlotStack(0, "metal.ore", 100))),
                )
                wire("s", "Power Out A", "br", "Power In")
                wire("br", "Branch Out", "f", "Power In")
            }.build(),
        )

        sim.advanceSeconds(60.0)

        assertEquals(100, sim.held("metal.ore"))
        assertFalse(sim.adaptor().ovenOn)
        assertTrue(ProblemFinder.find(sim).any { it.type == PlanProblemType.UNDERPOWERED })
    }

    @Test
    fun `an electric furnace stops with its power and starts again with it`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(genericSource, "s")
                add(electricSwitch, "sw", ElementSettings(switchedOn = true))
                add(
                    electricFurnace,
                    "f",
                    ElementSettings(contents = listOf(SlotStack(0, "metal.ore", 100))),
                )
                wire("s", "Power Out A", "sw", "Power In")
                wire("sw", "Power Out", "f", "Power In")
            }.build(),
        )

        sim.advanceSeconds(30.0)
        assertTrue(sim.adaptor().ovenOn)
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(30.0)
        assertFalse(sim.adaptor().ovenOn)
        val cold = sim.held("metal.ore")
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(30.0)
        assertTrue(sim.adaptor().ovenOn)
        assertTrue(sim.held("metal.ore") < cold)
    }

    @Test
    fun `an unlit furnace does nothing`() {
        val sim = oven(
            listOf(SlotStack(0, "wood", 100), SlotStack(1, "metal.ore", 100)),
            lit = false,
        )

        sim.advanceSeconds(60.0)

        assertEquals(100, sim.held("metal.ore"))
        assertEquals(100, sim.held("wood"))
    }

    @Test
    fun `an electric furnace smelts while it has 3 rW and needs no wood`() {
        val ore = listOf(SlotStack(0, "metal.ore", 100))
        val powered = simOf(
            PlanBuilder().apply {
                add(genericSource, "s")
                add(electricFurnace, "f", ElementSettings(contents = ore))
                wire("s", "Power Out A", "f", "Power In")
            }.build(),
        )
        val unpowered = oven(ore, part = electricFurnace)

        // Power reaches it a moment after the start, so it cooks from then on.
        powered.advanceSeconds(105.0)
        unpowered.advanceSeconds(105.0)

        assertEquals(10, powered.held("metal.fragments"))
        assertEquals(0, unpowered.held("metal.fragments"))
        assertEquals(3, electricFurnace.consumption)
    }
}
