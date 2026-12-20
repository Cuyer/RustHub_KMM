package pl.cuyer.rusthub.domain.model.electricity

import kotlinx.serialization.descriptors.elementNames
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A plan's stored shape changes only with a schema bump (doc §9.4). An app edits every plan up
 * to its own [ElectricityPlan.CURRENT_SCHEMA] and drops on its next save what it cannot read: an
 * unknown field, or an enum value it reads as the default. Sync then carries that save to the
 * account's other phones. So a new field, or a new value of an enum a plan stores, raises
 * CURRENT_SCHEMA, and these lists change with it.
 */
class PlanSchemaShapeTest {

    @Test
    fun `schema 2's fields are frozen`() {
        assertEquals(2, ElectricityPlan.CURRENT_SCHEMA)
        assertEquals(
            listOf(
                "id", "name", "schemaVersion", "createdAtMs", "updatedAtMs", "startHour",
                "elements", "wires",
            ),
            ElectricityPlan.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "id", "shortName", "x", "y", "settings",
            ),
            PlacedElement.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "label", "branchAmount", "timerSeconds", "counterTarget", "rfFrequency",
                "switchedOn", "waterSource", "windPercent", "startLevelPercent", "conveyor",
                "contents",
            ),
            ElementSettings.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "id", "fromElementId", "fromPort", "toElementId", "toPort", "kind", "color",
            ),
            Wire.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "mode", "filters",
            ),
            ConveyorSettings.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "item", "category", "maxInDestination", "buffer", "keepInSource",
            ),
            ConveyorFilter.serializer().descriptor.elementNames.toList(),
        )
        assertEquals(
            listOf(
                "slot", "item", "amount",
            ),
            SlotStack.serializer().descriptor.elementNames.toList(),
        )
    }

    @Test
    fun `schema 2's stored enum values are frozen`() {
        assertEquals(
            listOf(
                "ANY", "ALL", "EXCEPT",
            ),
            ConveyorMode.entries.map { it.name },
        )
        assertEquals(
            listOf(
                "FRESH", "SALT",
            ),
            WaterSource.entries.map { it.name },
        )
        assertEquals(
            listOf(
                "ELECTRIC", "FLUID", "KINETIC", "INDUSTRIAL", "GENERIC",
            ),
            IoKind.entries.map { it.name },
        )
        assertEquals(
            listOf(
                "GRAY", "RED", "GREEN", "BLUE", "YELLOW", "PINK", "PURPLE", "ORANGE", "WHITE",
                "LIGHT_BLUE",
            ),
            WireColor.entries.map { it.name },
        )
    }
}
