package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SheetSubjectTest {

    private val battery = PlacedElement("b", "test.source", 0f, 0f)
    private val wire = Wire(
        id = "w",
        fromElementId = "b",
        fromPort = "Power Out",
        toElementId = "c",
        toPort = "Power In",
        kind = IoKind.ELECTRIC,
    )
    private val plan = ElectricityPlan(
        id = "p",
        name = "Plan",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(battery),
        wires = listOf(wire),
    )
    private val emptied = plan.copy(elements = emptyList(), wires = emptyList())

    @Test
    fun `a deleted element's sheet keeps showing it as it slides away`() =
        assertEquals(battery, sheetElement(emptied, "b", last = battery))

    @Test
    fun `an element in the plan shows as the plan has it`() {
        val labelled = battery.copy(settings = ElementSettings(label = "Kitchen"))
        val edited = plan.copy(elements = listOf(labelled))
        assertEquals(labelled, sheetElement(edited, "b", last = battery))
    }

    @Test
    fun `a sheet never shows another element than its selection`() =
        assertNull(sheetElement(emptied, "x", last = battery))

    @Test
    fun `a deleted wire's sheet keeps showing it as it slides away`() =
        assertEquals(wire, sheetWire(emptied, "w", last = wire))
}
