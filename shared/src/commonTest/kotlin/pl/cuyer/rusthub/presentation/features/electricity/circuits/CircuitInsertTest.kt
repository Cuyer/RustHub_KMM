package pl.cuyer.rusthub.presentation.features.electricity.circuits

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.WaterSource
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter

class CircuitInsertTest {

    /** The real catalog with the storage lists' containers, as the editor builds it. */
    private val catalog = CatalogFixtures.all
    private val rules = ElectricityRules.Default

    private fun empty() = ElectricityPlan(id = "p", name = "p", createdAtMs = 0, updatedAtMs = 0)

    /** Two ceiling lights, `e1` and `e7`, and one wire `w3` between them. */
    private fun planWithIds() = empty().copy(
        elements = listOf(
            PlacedElement("e1", "ceilinglight", 0f, 0f),
            PlacedElement("e7", "ceilinglight", 0f, 190f),
        ),
        wires = listOf(
            Wire(
                id = "w3",
                fromElementId = "e1",
                fromPort = "Passthrough",
                toElementId = "e7",
                toPort = "Power In",
                kind = IoKind.ELECTRIC,
            ),
        ),
    )

    @Test
    fun `every circuit builds whole with the real catalog`() {
        for (circuit in ElectricityCircuits.all) {
            val result = CircuitInsert.insert(empty(), circuit, catalog, rules)
            assertEquals(0, result.partsLeftOut, circuit.id)
            assertEquals(circuit.parts.size, result.plan.elements.size, circuit.id)
            assertEquals(circuit.wires.size, result.wiresAdded, circuit.id)
        }
    }

    @Test
    fun `there are fifteen circuits with unique ids`() {
        assertEquals(
            listOf(
                "night_lights", "solar_battery", "turret_defense", "hbhf_alarm", "pad_trap",
                "button_toggle", "timer_light", "smart_lights", "farm_sprinklers", "sea_water",
                "sprinkler_switch", "industrial_box_to_box", "industrial_two_furnaces",
                "industrial_ore_sorter", "industrial_furnace_topup",
            ),
            ElectricityCircuits.all.map { it.id },
        )
    }

    @Test
    fun `industrial circuits leave containers out without storage lists`() {
        val circuit = ElectricityCircuits.byId("industrial_box_to_box")!!

        val noLists = catalog.filterKeys { it !in IndustrialParts.containers }

        val result = CircuitInsert.insert(empty(), circuit, noLists, rules)

        assertEquals(2, result.partsLeftOut)
        assertEquals(
            listOf("electric.fuelgenerator.small", "industrial.conveyor"),
            result.plan.elements.map { it.shortName },
        )
        assertEquals(1, result.wiresAdded)
    }

    @Test
    fun `an industrial circuit's start contents and filters reach the plan`() {
        val circuit = ElectricityCircuits.byId("industrial_furnace_topup")!!

        val result = CircuitInsert.insert(empty(), circuit, catalog, rules)

        val box = result.plan.elements.first { it.shortName == "box.wooden.large" }
        val conveyor = result.plan.elements.first { it.shortName == "industrial.conveyor" }
        assertEquals(5000, box.settings.contents.sumOf { it.amount })
        assertEquals(
            listOf(ConveyorFilter("metal.ore", maxInDestination = 1000)),
            conveyor.settings.conveyor?.filters,
        )
    }

    @Test
    fun `a circuit lands right of the plan, level with its top`() {
        val plan = PlanEdits.addElement(empty(), "ceilinglight", 10_000f, -40f).first
        val result =
            CircuitInsert.insert(plan, ElectricityCircuits.byId("hbhf_alarm")!!, catalog, rules)
        val solar = result.plan.elements.first { it.id == result.elementIds[0] }
        assertEquals(10_000f + CircuitInsert.GAP, solar.x)
        assertEquals(-40f, solar.y)
    }

    @Test
    fun `an empty plan gets the circuit at the origin`() {
        assertEquals(0f to 0f, CircuitInsert.origin(empty()))
    }

    @Test
    fun `ids continue after the highest in use`() {
        val result = CircuitInsert.insert(
            planWithIds(),
            ElectricityCircuits.byId("pad_trap")!!,
            catalog,
            rules,
        )
        assertEquals(listOf("e8", "e9", "e10"), result.elementIds)
        assertEquals(listOf("w3", "w4", "w5"), result.plan.wires.map { it.id })
    }

    @Test
    fun `a missing part is left out with its wires`() {
        val trimmed = catalog - "electric.teslacoil"
        val result = CircuitInsert.insert(
            empty(),
            ElectricityCircuits.byId("pad_trap")!!,
            trimmed,
            rules,
        )
        assertEquals(1, result.partsLeftOut)
        assertEquals(listOf("e1", "e2", null), result.elementIds)
        assertEquals(1, result.wiresAdded)
    }

    @Test
    fun `overrides apply on top of the part defaults`() {
        val result = CircuitInsert.insert(
            empty(),
            ElectricityCircuits.byId("timer_light")!!,
            catalog,
            rules,
        )
        val settings = result.plan.elements.associate { it.shortName to it.settings }
        assertEquals(30, settings.getValue("electric.timer").timerSeconds)
        assertTrue(settings.getValue("electric.fuelgenerator.small").switchedOn)
    }

    @Test
    fun `a part's start level and water source carry over`() {
        val sprinklers = CircuitInsert.insert(
            empty(),
            ElectricityCircuits.byId("sprinkler_switch")!!,
            catalog,
            rules,
        ).plan.elements.associate { it.shortName to it.settings }
        val sea = CircuitInsert.insert(
            empty(),
            ElectricityCircuits.byId("sea_water")!!,
            catalog,
            rules,
        ).plan.elements.associate { it.shortName to it.settings }

        assertEquals(100, sprinklers.getValue("water.barrel").startLevelPercent)
        assertEquals(WaterSource.SALT, sea.getValue("waterpump").waterSource)
    }
}
