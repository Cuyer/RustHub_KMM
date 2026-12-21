package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.data.electricity.engine.entity.LiquidContainer
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitInsert
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor

/** Every ready-made circuit does what its card says (doc §10.12), run through the engine. */
class CircuitClaimsTest {

    /** The real catalog with the storage lists' containers, as the editor builds it. */
    private val catalog = CatalogFixtures.all

    private fun Simulation.held(id: String, item: String) =
        (entity(id) as IndustrialStorageAdaptor).container
            .let { it.totalAmount(item, 0 until it.capacity) }

    private fun Simulation.items(id: String): Set<String> =
        (entity(id) as IndustrialStorageAdaptor).container.stacks().mapTo(HashSet()) { it.item }

    private fun build(id: String): Pair<Simulation, List<String>> {
        val plan = ElectricityPlan(id = "p", name = "p", createdAtMs = 0, updatedAtMs = 0)
        val result = CircuitInsert.insert(
            plan,
            ElectricityCircuits.byId(id)!!,
            catalog,
            ElectricityRules.Default,
        )
        return simOf(result.plan, catalog = catalog) to result.elementIds.map { it!! }
    }

    /** Runs on to [hour] hours after the 12:00 start (14.0 is 14:00, 29.0 is 05:00 next day). */
    private fun Simulation.runTo(hour: Double) =
        advanceSeconds(clock.gameSecondsAfterHours(hour - 12.0) - gameSeconds)

    private fun Simulation.powered(id: String) = entity(id)!!.hasPower


    @Test
    fun `smelting furnaces fill the output box with what they make`() {
        val (sim, ids) = build("smelt_furnaces")
        val ore = ids[0]
        val output = ids[10]
        sim.advanceSeconds(300.0)
        assertTrue(sim.held(output, "metal.fragments") > 0, "fragments")
        assertTrue(sim.held(output, "sulfur") > 0, "sulfur")
        assertTrue(sim.held(output, "charcoal") > 0, "charcoal")
        assertEquals(setOf("metal.fragments", "sulfur", "charcoal"), sim.items(output))
        assertTrue(sim.held(ore, "metal.ore") < 1000, "ore left the box")
        // The box holds enough wood to keep both furnaces lit for the first hour.
        sim.advanceSeconds(3300.0)
        for (furnace in listOf(ids[5], ids[6])) {
            assertTrue((sim.entity(furnace) as IndustrialStorageAdaptor).ovenOn, furnace)
        }
    }

    @Test
    fun `electric furnaces smelt with no wood`() {
        val (sim, ids) = build("smelt_electric")
        val output = ids[10]
        sim.advanceSeconds(300.0)
        assertTrue(sim.held(output, "metal.fragments") > 0, "fragments")
        assertTrue(sim.held(output, "sulfur") > 0, "sulfur")
        assertEquals(setOf("metal.fragments", "sulfur"), sim.items(output))
    }

    @Test
    fun `sorted smelting puts fragments in one box and the rest in the other`() {
        val (sim, ids) = build("smelt_sorted")
        sim.advanceSeconds(300.0)
        assertEquals(setOf("metal.fragments"), sim.items(ids[8]))
        assertEquals(setOf("sulfur", "charcoal"), sim.items(ids[9]))
    }

    @Test
    fun `the loot sorter sends each category to its box and keeps the rest`() {
        val (sim, ids) = build("loot_sorter")
        sim.advanceSeconds(60.0)
        assertEquals(setOf("metal.fragments", "stones"), sim.items(ids[7]))
        assertEquals(setOf("gears", "techparts"), sim.items(ids[8]))
        assertEquals(setOf("rifle.ak"), sim.items(ids[9]))
        assertEquals(setOf("ammo.rifle"), sim.items(ids[0]))
    }

    @Test
    fun `night lights stay off by day and come on after dark`() {
        val (sim, ids) = build("night_lights")
        sim.runTo(14.0)
        assertFalse(sim.powered(ids[4]), "first light at 14:00")
        assertFalse(sim.powered(ids[5]), "second light at 14:00")
        for (hour in listOf(22.0, 28.0)) {
            sim.runTo(hour)
            assertTrue(sim.powered(ids[4]), "first light at $hour")
            assertTrue(sim.powered(ids[5]), "second light at $hour")
        }
    }

    @Test
    fun `every circuit runs without problems`() {
        for (circuit in ElectricityCircuits.all) {
            val (sim, _) = build(circuit.id)
            for (hour in listOf(12.0 + 2.0 / 3600, 14.0, 22.0, 28.0)) {
                sim.runTo(hour)
                assertEquals(emptyList(), ProblemFinder.find(sim), "${circuit.id} at $hour")
            }
        }
    }

    @Test
    fun `solar battery keeps the lights on through the night`() {
        val (sim, ids) = build("solar_battery")
        for (hour in listOf(23.0, 29.0)) {
            sim.runTo(hour)
            assertTrue(sim.powered(ids[5]), "first light at $hour")
            assertTrue(sim.powered(ids[6]), "second light at $hour")
        }
    }

    @Test
    fun `turret defense powers both turrets and the sam site`() {
        val (sim, ids) = build("turret_defense")
        sim.advanceSeconds(600.0)
        assertTrue(sim.powered(ids[3]), "sam site")
        assertTrue(sim.powered(ids[5]), "first turret")
        assertTrue(sim.powered(ids[6]), "second turret")
    }

    @Test
    fun `hbhf alarm lights the siren when triggered`() {
        val (sim, ids) = build("hbhf_alarm")
        sim.advanceSeconds(600.0)
        assertFalse(sim.powered(ids[3]), "siren before anyone comes")
        sim.act(PlayerAction.Toggle(ids[2]))
        sim.settle()
        assertTrue(sim.powered(ids[3]), "siren once someone comes")
    }

    @Test
    fun `pad trap fires the coil while the pad is pressed`() {
        val (sim, ids) = build("pad_trap")
        sim.advanceSeconds(10.0)
        assertFalse(sim.powered(ids[2]), "coil before the pad is pressed")
        sim.act(PlayerAction.Toggle(ids[1]))
        sim.settle()
        assertTrue(sim.powered(ids[2]), "coil while the pad is pressed")
    }

    @Test
    fun `one button toggles the light on and off`() {
        val (sim, ids) = build("button_toggle")
        sim.advanceSeconds(10.0)
        assertFalse(sim.powered(ids[4]), "light before the first press")
        sim.act(PlayerAction.Press(ids[2]))
        sim.advanceSeconds(2.0)
        assertTrue(sim.powered(ids[4]), "light after the first press")
        sim.advanceSeconds(10.0)
        assertTrue(sim.powered(ids[4]), "light once the button lets go")
        sim.act(PlayerAction.Press(ids[2]))
        sim.advanceSeconds(2.0)
        assertFalse(sim.powered(ids[4]), "light after the second press")
    }

    @Test
    fun `timer light stays on for thirty seconds`() {
        val (sim, ids) = build("timer_light")
        sim.advanceSeconds(10.0)
        assertFalse(sim.powered(ids[4]), "light before the press")
        sim.act(PlayerAction.Press(ids[2]))
        sim.advanceSeconds(2.0)
        assertTrue(sim.powered(ids[4]), "light after the press")
        sim.advanceSeconds(29.0)
        assertFalse(sim.powered(ids[4]), "light 31 s after the press")
    }

    @Test
    fun `smart lights come on when the switch is toggled`() {
        val (sim, ids) = build("smart_lights")
        sim.advanceSeconds(600.0)
        for (light in 4..6) assertFalse(sim.powered(ids[light]), "light $light before the switch")
        sim.act(PlayerAction.Toggle(ids[2]))
        sim.settle()
        for (light in 4..6) assertTrue(sim.powered(ids[light]), "light $light after the switch")
    }

    @Test
    fun `farm sprinklers spray from the catcher`() {
        val (sim, ids) = build("farm_sprinklers")
        sim.advanceSeconds(10.0)
        for (sprinkler in 2..4) assertTrue(sim.powered(ids[sprinkler]), "sprinkler $sprinkler")
    }

    @Test
    fun `sea water fills the barrel with fresh water`() {
        val (sim, ids) = build("sea_water")
        sim.advanceSeconds(300.0)
        val barrel = sim.entity(ids[4]) as LiquidContainer
        assertEquals(WaterSource.FRESH, barrel.liquid)
        assertTrue(barrel.amount > 0, "${barrel.amount} ml")
    }

    @Test
    fun `sprinklers wait for the switch`() {
        val (sim, ids) = build("sprinkler_switch")
        sim.advanceSeconds(10.0)
        assertFalse(sim.powered(ids[4]), "first sprinkler before the switch")
        assertFalse(sim.powered(ids[5]), "second sprinkler before the switch")
        sim.act(PlayerAction.Toggle(ids[1]))
        sim.advanceSeconds(3.0)
        assertTrue(sim.powered(ids[4]), "first sprinkler after the switch")
        assertTrue(sim.powered(ids[5]), "second sprinkler after the switch")
    }
}
