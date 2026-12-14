package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricFuelgeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSprinkler
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSwitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.poweredWaterPurifier
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.EMPTY
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.POWER_LOST
import pl.cuyer.rusthub.domain.model.electricity.WaterSource.SALT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Doc §7.43. */
class WaterCircuitTest {

    @Test
    fun `pump without power stops and sprinklers behind it stop`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(electricFuelgeneratorSmall, "gen", ElementSettings(switchedOn = true))
                add(electricSwitch, "sw", ElementSettings(switchedOn = true))
                add(waterpump, "pump")
                add(waterBarrel, "b", level(5))
                add(electricSprinkler, "s1")
                add(electricSprinkler, "s2")
                wire("gen", "Power Out", "sw", "Power In")
                wire("sw", "Power Out", "pump", "Power In")
                wire("pump", "Water Output", "b", "Water In")
                wire("b", "Water Out", "s1", "Water In")
                wire("s1", "Passthrough", "s2", "Water In")
            }.build(),
        )
        val sprinklers = listOf("s1", "s2")

        sim.advanceSeconds(30.0)
        sim.act(PlayerAction.Toggle("sw"))
        sim.advanceSeconds(11.0)
        val pumpAfterCut = sim.stored("pump")
        sim.advanceSeconds(249.0)
        val runningAt290 = sprinklers.map { sim.entity(it)!!.isOn }
        sim.advanceSeconds(10.0)

        assertEquals(160, pumpAfterCut)
        assertEquals(listOf(POWER_LOST to 30.0, EMPTY to 199.1), sim.eventsOf("pump"))
        assertEquals(listOf(EMPTY to 293.0), sim.eventsOf("b").filter { it.first == EMPTY })
        assertEquals(listOf(true, true), runningAt290)
        sprinklers.forEach { id ->
            assertFalse(sim.entity(id)!!.isOn)
            assertEquals(listOf(POWER_LOST to 293.0), sim.eventsOf(id))
        }
    }

    @Test
    fun `a powered purifier purifies the salt water a pump feeds it`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(genericSource, "g")
                add(waterpump, "pump", ElementSettings(waterSource = SALT))
                add(poweredWaterPurifier, "p")
                wire("g", "Power Out A", "pump", "Power In")
                wire("g", "Power Out B", "p", "Power In")
                wire("pump", "Water Output", "p", "Water In")
            }.build(),
        )

        sim.advanceSeconds(60.5)

        assertEquals(15, sim.freshIn("p"))
        assertEquals(0, sim.stored("p"))
        assertEquals(310, sim.stored("pump"))
    }
}
