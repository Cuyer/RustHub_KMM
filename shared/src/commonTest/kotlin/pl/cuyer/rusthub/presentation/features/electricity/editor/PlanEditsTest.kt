package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class PlanEditsTest {

    private val catalog = listOf(
        CatalogFixtures.genericSource,
        CatalogFixtures.genericConsumer,
        CatalogFixtures.waterpump,
        CatalogFixtures.waterBarrel,
        CatalogFixtures.electricalMemorycell,
    ).associateBy { it.shortName }

    private fun plan(vararg elements: Pair<String, String>, wires: List<Wire> = emptyList()) =
        ElectricityPlan(
            id = "p",
            name = "Plan",
            createdAtMs = 0,
            updatedAtMs = 0,
            elements = elements.map { (id, shortName) -> PlacedElement(id, shortName, 0f, 0f) },
            wires = wires,
        )

    /** Source "s", consumer "c", pump "p", barrel "b" and memory cell "m". */
    private val parts = plan(
        "s" to "test.source",
        "c" to "test.consumer",
        "p" to "waterpump",
        "b" to "water.barrel",
        "m" to "electrical.memorycell",
    )

    private fun link(
        plan: ElectricityPlan,
        from: String,
        fromPort: String,
        to: String,
        toPort: String,
    ): ConnectResult =
        PlanEdits.connect(plan, catalog, PortRef(from, fromPort), PortRef(to, toPort))

    private fun connected(result: ConnectResult): ElectricityPlan =
        assertIs<ConnectResult.Connected>(result).plan

    @Test
    fun `new ids continue after the highest existing one`() {
        val withIds = plan("e1" to "test.source", "e2" to "test.source", "e7" to "test.source",
            "s" to "test.source")
            .copy(wires = listOf(Wire("w3", "e1", "Power Out A", "e2", "x", IoKind.ELECTRIC)))

        assertEquals("e8", PlanEdits.nextElementId(withIds))
        assertEquals("e1", PlanEdits.nextElementId(plan()))
        assertEquals("w4", PlanEdits.nextWireId(withIds))
        assertEquals("w1", PlanEdits.nextWireId(plan()))
    }

    @Test
    fun `adding an element places it with the given settings`() {
        val settings = ElementSettings(label = "Gate")

        val (added, id) = PlanEdits.addElement(plan(), "test.consumer", 10f, 20f, settings)

        assertEquals(listOf(PlacedElement(id, "test.consumer", 10f, 20f, settings)), added.elements)
    }

    @Test
    fun `moving an element changes only its position`() {
        val moved = PlanEdits.moveElement(parts, "c", 5f, 6f)

        assertEquals(PlacedElement("c", "test.consumer", 5f, 6f), moved.elements[1])
        assertEquals(parts.elements - parts.elements[1], moved.elements - moved.elements[1])
    }

    @Test
    fun `deleting an element removes its wires`() {
        val wired = connected(
            link(parts, "s", "Power Out A", "c", "Power In"),
        )
        val more = connected(
            link(wired, "s", "Power Out B", "p", "Power In"),
        )

        val deleted = PlanEdits.deleteElement(more, "c")

        assertEquals(listOf("s", "p", "b", "m"), deleted.elements.map { it.id })
        assertEquals(listOf("p"), deleted.wires.map { it.toElementId })
    }

    @Test
    fun `duplicating copies settings with an offset of 64 and no wires`() {
        val labelled = ElementSettings(label = "L")
        val source = parts.copy(
            elements = parts.elements.map {
                if (it.id != "c") it else it.copy(x = 1f, y = 2f, settings = labelled)
            },
        )
        val wired = connected(
            link(source, "s", "Power Out A", "c", "Power In"),
        )

        val (copy, id) = PlanEdits.duplicateElement(wired, "c")!!

        assertEquals(
            PlacedElement(id, "test.consumer", 65f, 66f, ElementSettings(label = "L")),
            copy.elements.last(),
        )
        assertEquals(wired.wires, copy.wires)
    }

    @Test
    fun `duplicating a missing element is null`() {
        assertNull(PlanEdits.duplicateElement(parts, "nope"))
    }

    @Test
    fun `connect stores the wire output first, whichever port the drag started on`() {
        val result = PlanEdits.connect(
            parts, catalog, PortRef("c", "Power In"), PortRef("s", "Power Out A"),
        )

        val wire = connected(result).wires.single()
        assertEquals(
            Wire("w1", "s", "Power Out A", "c", "Power In", IoKind.ELECTRIC, color = null),
            wire,
        )
        assertEquals("w1", assertIs<ConnectResult.Connected>(result).wireId)
    }

    @Test
    fun `a new wire takes the ports' kind and the default colour`() {
        val water = connected(
            link(parts, "p", "Water Output", "b", "Water In"),
        )

        assertEquals(IoKind.FLUID, water.wires.single().kind)
        assertNull(water.wires.single().color)
    }

    @Test
    fun `power to water is refused`() {
        assertEquals(
            ConnectResult.Rejected(ConnectRejection.KIND_MISMATCH),
            link(parts, "s", "Power Out A", "b", "Water In"),
        )
    }

    @Test
    fun `output to output is refused`() {
        assertEquals(
            ConnectResult.Rejected(ConnectRejection.NOT_OUTPUT_TO_INPUT),
            link(parts, "s", "Power Out A", "c", "Power Out"),
        )
    }

    @Test
    fun `input to input is refused`() {
        assertEquals(
            ConnectResult.Rejected(ConnectRejection.NOT_OUTPUT_TO_INPUT),
            link(parts, "c", "Power In", "p", "Power In"),
        )
    }

    @Test
    fun `a port with a wire is refused at either end`() {
        val wired = connected(
            link(parts, "s", "Power Out A", "c", "Power In"),
        )

        assertEquals(
            ConnectResult.Rejected(ConnectRejection.PORT_TAKEN),
            link(wired, "s", "Power Out A", "p", "Power In"),
        )
        assertEquals(
            ConnectResult.Rejected(ConnectRejection.PORT_TAKEN),
            link(wired, "s", "Power Out B", "c", "Power In"),
        )
    }

    @Test
    fun `a port the catalog does not list is refused`() {
        val unknown = PlacedElement("x", "gone.item", 0f, 0f)
        val withUnknown = parts.copy(elements = parts.elements + unknown)

        assertEquals(
            ConnectResult.Rejected(ConnectRejection.UNKNOWN_PORT),
            link(withUnknown, "s", "Power Out A", "x", "Power In"),
        )
        assertEquals(
            ConnectResult.Rejected(ConnectRejection.UNKNOWN_PORT),
            link(parts, "s", "Power Out Z", "c", "Power In"),
        )
    }

    @Test
    fun `an element may be wired into itself`() {
        val result = PlanEdits.connect(
            parts, catalog, PortRef("m", "Inverted Output"), PortRef("m", "Toggle"),
        )

        assertIs<ConnectResult.Connected>(result)
    }

    @Test
    fun `check agrees with connect`() {
        val wired = connected(
            link(parts, "s", "Power Out A", "c", "Power In"),
        )
        val pairs = listOf(
            PortRef("s", "Power Out B") to PortRef("p", "Power In"),
            PortRef("s", "Power Out A") to PortRef("b", "Water In"),
            PortRef("s", "Power Out B") to PortRef("c", "Power Out"),
            PortRef("s", "Power Out A") to PortRef("p", "Power In"),
            PortRef("x", "Power In") to PortRef("c", "Power In"),
        )

        pairs.forEach { (a, b) ->
            assertEquals(
                (PlanEdits.connect(wired, catalog, a, b) as? ConnectResult.Rejected)?.reason,
                PlanEdits.check(wired, catalog, a, b),
            )
        }
    }

    @Test
    fun `deleting a wire and colouring one touch only that wire`() {
        val wired = connected(
            link(parts, "s", "Power Out A", "c", "Power In"),
        )

        val red = PlanEdits.setWireColor(wired, "w1", WireColor.RED)

        assertEquals(WireColor.RED, red.wires.single().color)
        assertEquals(emptyList(), PlanEdits.deleteWire(wired, "w1").wires)
    }

    @Test
    fun `settings replace only that element's settings`() {
        val updated = PlanEdits.updateSettings(parts, "m", ElementSettings(switchedOn = true))

        assertEquals(ElementSettings(switchedOn = true), updated.elements.last().settings)
        assertEquals(parts.elements.dropLast(1), updated.elements.dropLast(1))
    }
}
