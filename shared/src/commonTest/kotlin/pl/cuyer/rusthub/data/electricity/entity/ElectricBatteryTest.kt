package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.FULL
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.5. */
class ElectricBatteryTest {

    /** [source] into battery "b"; consumer "c" on Power Output when [consumer] is given. */
    private fun plan(
        source: ElectricityComponent? = CatalogFixtures.genericSource,
        startLevel: Int = 0,
        consumer: ElectricityComponent? = null,
        battery: ElectricityComponent = electricBatteryRechargableSmall,
        startHour: Double = 12.0,
        splitSource: Boolean = false,
        fullOutputConsumer: Boolean = false,
    ): ElectricityPlan = PlanBuilder().apply {
        add(battery, "b", ElementSettings(startLevelPercent = startLevel))
        if (source != null) {
            add(source, "s")
            wire("s", source.outputs.first().name, "b", "Power In")
            if (splitSource) {
                add(CatalogFixtures.genericConsumer, "other")
                wire("s", source.outputs[1].name, "other", "Power In")
            }
        }
        if (consumer != null) {
            add(consumer, "c")
            wire("b", "Power Output", "c", "Power In")
        }
        if (fullOutputConsumer) {
            add(CatalogFixtures.genericConsumer, "f")
            wire("b", "Fully Charged", "f", "Power In")
        }
    }.build(startHour)

    private fun stored(sim: Simulation) =
        sim.snapshot().elements.getValue("b").stored

    @Test
    fun `a battery stores 80 percent of its input`() {
        val sim = simOf(plan(splitSource = true))

        sim.advanceSeconds(11.0)

        assertEquals(50, sim.snapshot().elements.getValue("b").input)
        assertEquals(400, stored(sim))
    }

    @Test
    fun `a battery takes at most four times its output`() {
        val sim = simOf(plan())

        sim.advanceSeconds(11.0)

        assertEquals(480, stored(sim))
    }

    @Test
    fun `a battery supplies up to its maximum output`() {
        val sim = simOf(
            plan(source = null, startLevel = 100, consumer = electricBatteryRechargableLarge),
        )

        sim.advanceSeconds(1.0)

        assertEquals(15, sim.snapshot().wires.getValue("w1").amount)
        assertTrue(sim.snapshot().elements.getValue("b").on)
    }

    @Test
    fun `a battery drains what its consumers need and empties`() {
        val sim = simOf(
            plan(source = null, startLevel = 1, consumer = CatalogFixtures.genericConsumer),
        )

        sim.advanceSeconds(48.5)
        assertEquals(5, stored(sim))
        assertEquals(1, sim.snapshot().elements.getValue("b").levelPercent)
        sim.advanceSeconds(1.0)

        assertEquals(0, stored(sim))
        assertEquals(listOf(49.0), sim.events.filter { it.type == EMPTY }.map { it.gameSeconds })
        assertEquals(
            listOf(49.0),
            sim.events
                .filter { it.elementId == "c" && it.type == POWER_LOST }
                .map { it.gameSeconds },
        )
        sim.advanceSeconds(1.0)
        assertFalse(sim.snapshot().elements.getValue("b").on)
    }

    @Test
    fun `a battery stops charging at full and reports it`() {
        val sim = simOf(plan(startLevel = 99, fullOutputConsumer = true))

        sim.advanceSeconds(5.5)
        assertEquals(99, sim.snapshot().elements.getValue("b").levelPercent)
        sim.advanceSeconds(1.0)
        assertEquals(listOf(6.0), sim.events.filter { it.type == FULL }.map { it.gameSeconds })
        assertEquals(100, sim.snapshot().elements.getValue("b").levelPercent)
        assertEquals(1, sim.snapshot().elements.getValue("f").input)
        sim.advanceSeconds(15.0)

        assertEquals(24000, stored(sim))
    }

    @Test
    fun `a battery charges and supplies at the same time`() {
        val sim = simOf(plan(startLevel = 50, consumer = CatalogFixtures.genericConsumer))

        sim.advanceSeconds(11.0)

        assertEquals(12430, stored(sim))
        assertEquals(15, sim.snapshot().elements.getValue("c").input)
    }

    @Test
    fun `a battery starts at its start level`() {
        val sim = simOf(
            plan(source = null, startLevel = 50, battery = electricBatteryRechargableLarge),
        )

        val b = sim.snapshot().elements.getValue("b")
        assertEquals(720000, b.stored)
        assertEquals(50, b.levelPercent)
    }

    @Test
    fun `clamps out of range start level`() {
        val over = simOf(plan(source = null, startLevel = 140)).snapshot().elements.getValue("b")
        val under = simOf(plan(source = null, startLevel = -5)).snapshot().elements.getValue("b")

        assertEquals(24000, over.stored)
        assertEquals(100, over.levelPercent)
        assertEquals(0, under.stored)
        assertEquals(0, under.levelPercent)
    }

    @Test
    fun `a battery is a root source`() {
        val b = simOf(plan(source = null)).entity("b")!!

        assertTrue(b.isRootEntity())
        assertEquals(0, b.consumptionAmount())
        assertFalse(b.logsPower)
    }

    @Test
    fun `empties at night`() {
        val sim = simOf(
            plan(
                source = CatalogFixtures.electricSolarpanelLarge,
                consumer = CatalogFixtures.genericConsumer,
                startHour = 15.0,
            ),
        )
        val dusk = sim.clock.gameSecondsAfterHours(3.0)

        sim.advanceSeconds(dusk)
        val atDusk = stored(sim)!!
        sim.advanceSeconds(sim.clock.gameSecondsAfterHours(15.0) - dusk)

        assertTrue(atDusk > 100, "stored $atDusk at dusk")
        val empty = sim.events.filter { it.type == EMPTY }.map { it.gameSeconds }
        assertEquals(1, empty.size, "empty at $empty")
        assertTrue(sim.clock.isNight(empty.single()))
        val expected = dusk + (atDusk - 5) / 5.0
        assertTrue(abs(empty.single() - expected) <= 3.0, "empty at $empty, expected $expected")
    }

    @Test
    fun `battery stays in bounds over ten days`() {
        val sim = simOf(
            plan(
                source = CatalogFixtures.electricSolarpanelLarge,
                battery = electricBatteryRechargableLarge,
                consumer = CatalogFixtures.genericConsumer,
            ),
        )
        val capacity = ElectricityRules.Default.param(
            RuleKeys.item(electricBatteryRechargableLarge.shortName, "maxCapactiySeconds"),
        )

        repeat(10) {
            sim.advanceSeconds(sim.clock.cycleSeconds)
            val stored = stored(sim)!!
            assertTrue(stored >= 0 && stored <= capacity, "stored $stored")
        }

        assertTrue(sim.samples.all { it.levels.getValue("b") in 0..100 })
        assertTrue(sim.samples.any { it.levels.getValue("b") > 0 })
    }
}
