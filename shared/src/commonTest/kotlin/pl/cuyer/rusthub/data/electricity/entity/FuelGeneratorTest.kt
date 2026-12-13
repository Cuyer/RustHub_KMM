package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricFuelgeneratorSmall
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import pl.cuyer.rusthub.data.electricity.step
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_OFF
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Doc §7.3. */
class FuelGeneratorTest {

    @Test
    fun `a generator switched on generates`() {
        val sim =
            simOf(sourceToConsumer(electricFuelgeneratorSmall, ElementSettings(switchedOn = true)))

        sim.step(60)

        assertEquals(40, sim.snapshot().wires.getValue("w1").amount)
        assertTrue(sim.snapshot().elements.getValue("s").on)
    }

    @Test
    fun `a generator switched off gives nothing`() {
        val sim = simOf(sourceToConsumer(electricFuelgeneratorSmall))

        sim.step(120)

        assertEquals(0, sim.snapshot().wires.getValue("w1").amount)
        assertFalse(sim.snapshot().elements.getValue("s").on)
    }

    @Test
    fun `toggling a generator switches it`() {
        val sim = simOf(sourceToConsumer(electricFuelgeneratorSmall))
        sim.step(120)

        sim.act(PlayerAction.Toggle("s"))
        sim.stepFrame()
        assertEquals(40, sim.snapshot().wires.getValue("w1").amount)
        sim.step(60)
        sim.act(PlayerAction.Toggle("s"))
        sim.stepFrame()

        assertEquals(0, sim.snapshot().wires.getValue("w1").amount)
        assertEquals(
            listOf(SWITCHED_ON, SWITCHED_OFF),
            sim.events.filter { it.elementId == "s" }.map { it.type },
        )
    }

    @Test
    fun `force start and force stop switch a generator`() {
        val start = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "p")
            add(electricFuelgeneratorSmall, "g")
            add(CatalogFixtures.genericConsumer, "c")
            wire("p", "Power Out A", "g", "Force Start")
            wire("g", "Power Out", "c", "Power In")
        }.build()
        val stop = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "p")
            add(electricFuelgeneratorSmall, "g", ElementSettings(switchedOn = true))
            add(CatalogFixtures.genericConsumer, "c")
            wire("p", "Power Out A", "g", "Force Stop")
            wire("g", "Power Out", "c", "Power In")
        }.build()

        val started = simOf(start).apply { step(120) }
        val stopped = simOf(stop).apply { step(120) }

        assertEquals(40, started.snapshot().elements.getValue("c").input)
        assertEquals(0, stopped.snapshot().elements.getValue("c").input)
    }
}
