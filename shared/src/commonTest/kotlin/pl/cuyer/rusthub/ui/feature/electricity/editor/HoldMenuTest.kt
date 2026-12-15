package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HoldMenuTest {

    private val catalog = CatalogFixtures.all

    private val plain = PlacedElement("a", "test.consumer", 0f, 0f)
    private val labelled = PlacedElement(
        "b",
        "test.consumer",
        100f,
        0f,
        settings = ElementSettings(label = "Kitchen"),
    )
    private val blank = PlacedElement(
        "c",
        "test.consumer",
        200f,
        0f,
        settings = ElementSettings(label = "  "),
    )
    private val unknown = PlacedElement("d", "gone.from.catalog", 300f, 0f)

    private val plan = ElectricityPlan(
        id = "p",
        name = "Plan",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(plain, labelled, blank, unknown),
        wires = listOf(
            Wire(
                id = "w1",
                fromElementId = "a",
                fromPort = "Power Out",
                toElementId = "b",
                toPort = "Power In",
                kind = IoKind.ELECTRIC,
            ),
        ),
    )

    private fun items(hold: BoardHold) = holdMenuItems(hold, plan, catalog)

    @Test
    fun `a part without a label offers to duplicate, add a label and delete`() {
        assertEquals(
            listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.ADD_LABEL, HoldMenuItem.DELETE),
            items(BoardHold.Element("a")),
        )
    }

    @Test
    fun `a labelled part offers to edit its label`() {
        assertEquals(
            listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.EDIT_LABEL, HoldMenuItem.DELETE),
            items(BoardHold.Element("b")),
        )
    }

    @Test
    fun `a blank label counts as none`() {
        assertEquals(
            listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.ADD_LABEL, HoldMenuItem.DELETE),
            items(BoardHold.Element("c")),
        )
    }

    @Test
    fun `a part whose item left the catalog can only be deleted`() {
        assertEquals(listOf(HoldMenuItem.DELETE), items(BoardHold.Element("d")))
    }

    @Test
    fun `a wire can only be deleted`() {
        assertEquals(listOf(HoldMenuItem.DELETE), items(BoardHold.Wire("w1")))
    }

    @Test
    fun `a port, a missing part or a missing wire has no menu`() {
        assertEquals(emptyList(), items(BoardHold.Port(PortRef("a", "Power In"))))
        assertEquals(emptyList(), items(BoardHold.Element("missing")))
        assertEquals(emptyList(), items(BoardHold.Wire("missing")))
    }

    @Test
    fun `a pick asks for what the sheet's icons ask for`() {
        assertEquals(
            ElectricityEditorAction.DuplicateElement("a"),
            holdMenuAction(BoardHold.Element("a"), HoldMenuItem.DUPLICATE),
        )
        assertEquals(
            ElectricityEditorAction.DeleteElement("a"),
            holdMenuAction(BoardHold.Element("a"), HoldMenuItem.DELETE),
        )
        assertEquals(
            ElectricityEditorAction.DeleteWire("w1"),
            holdMenuAction(BoardHold.Wire("w1"), HoldMenuItem.DELETE),
        )
    }

    @Test
    fun `a label pick is left to the screen, which opens the sheet`() {
        assertNull(holdMenuAction(BoardHold.Element("a"), HoldMenuItem.ADD_LABEL))
        assertNull(holdMenuAction(BoardHold.Element("b"), HoldMenuItem.EDIT_LABEL))
    }

    @Test
    fun `a part's menu hangs from the node as drawn`() {
        val transform = BoardTransform(offset = Offset(10f, 20f), scale = 2f)

        val press = Offset(999f, 999f)
        val menu = boardMenu(BoardHold.Element("b"), press, plan, catalog, transform)!!

        // "b" sits at (100, 0): on screen (210, 20), its node 28 units round, so 56 dp at 2x.
        val node = Rect(center = Offset(210f, 20f), radius = 56f)
        assertEquals(node, menuAnchor(menu, plan, transform))
        assertEquals(
            listOf(HoldMenuItem.DUPLICATE, HoldMenuItem.EDIT_LABEL, HoldMenuItem.DELETE),
            menu.items,
        )
    }

    @Test
    fun `a part's menu follows the board, and stays put once the part is gone`() {
        val held = BoardHold.Element("b")
        val menu = boardMenu(held, Offset.Zero, plan, catalog, BoardTransform())!!
        val moved = BoardTransform(offset = Offset(0f, -50f), scale = 1f)
        val deleted = plan.copy(elements = plan.elements.filterNot { it.id == "b" })

        val node = Rect(center = Offset(100f, -50f), radius = 28f)
        assertEquals(node, menuAnchor(menu, plan, moved))
        assertEquals(node, menuAnchor(menu, deleted, moved))
    }

    @Test
    fun `a wire's menu hangs from the press and follows the board`() {
        val transform = BoardTransform(offset = Offset(10f, 20f), scale = 2f)
        val press = Offset(50f, 60f)
        val menu = boardMenu(BoardHold.Wire("w1"), press, plan, catalog, transform)!!
        val moved = transform.copy(offset = Offset(15f, 20f))

        assertEquals(Rect(center = press, radius = 0f), menuAnchor(menu, plan, transform))
        assertEquals(Rect(center = Offset(55f, 60f), radius = 0f), menuAnchor(menu, plan, moved))
    }

    @Test
    fun `a hold with nothing to offer opens no menu`() {
        val port = BoardHold.Port(PortRef("a", "Power In"))

        assertNull(boardMenu(port, Offset.Zero, plan, catalog, BoardTransform()))
    }
}
