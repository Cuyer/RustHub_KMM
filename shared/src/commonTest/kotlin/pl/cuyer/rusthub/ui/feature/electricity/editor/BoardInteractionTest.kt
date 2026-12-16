package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectRejection
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertIs

class BoardInteractionTest {

    private val catalog: Map<String, ElectricityComponent> = CatalogFixtures.all

    private val source = PlacedElement("s", "test.source", 0f, 0f)
    private val consumer = PlacedElement("c", "test.consumer", 200f, 0f)
    private val wiredConsumer = PlacedElement("c2", "test.consumer", 200f, 200f)
    private val barrel = PlacedElement("b", "water.barrel", 400f, 0f)

    private val taken = Wire(
        id = "w1",
        fromElementId = "s",
        fromPort = "Power Out B",
        toElementId = "c2",
        toPort = "Power In",
        kind = IoKind.ELECTRIC,
    )

    private val plan = ElectricityPlan(
        id = "p",
        name = "Plan",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(source, consumer, wiredConsumer, barrel),
        wires = listOf(taken),
    )

    private val interaction = BoardInteraction(plan, catalog)

    private val outA = PortRef("s", "Power Out A")
    private val consumerIn = PortRef("c", "Power In")

    private fun at(ref: PortRef): Offset {
        val element = plan.elements.first { it.id == ref.elementId }
        val component = catalog.getValue(element.shortName)
        return portPosition(element, component, component.ports.first { it.name == ref.port })
    }

    @Test
    fun `a press on a port starts connecting with the compatible free ports lit`() {
        val gesture = interaction.press(at(outA), scale = 1f)

        // Not the source's own outputs, not an output, not the taken input, not water.
        assertEquals(
            BoardGesture.Connecting(
                from = outA,
                at = at(outA),
                lit = persistentSetOf(consumerIn),
                hover = null,
            ),
            gesture,
        )
    }

    @Test
    fun `releasing on a lit port connects, output first`() {
        val fromInput = interaction.press(at(consumerIn), scale = 1f)

        val outcome = interaction.release(fromInput, at(outA), scale = 1f)

        assertEquals(BoardOutcome.Act(ElectricityEditorAction.Connect(outA, consumerIn)), outcome)
    }

    @Test
    fun `releasing on an unlit port is refused with the check's reason`() {
        val gesture = interaction.press(at(outA), scale = 1f)

        val onTaken = interaction.release(gesture, at(PortRef("c2", "Power In")), scale = 1f)
        val onWater = interaction.release(gesture, at(PortRef("b", "Water In")), scale = 1f)

        assertEquals(BoardOutcome.Refused(ConnectRejection.PORT_TAKEN), onTaken)
        assertEquals(BoardOutcome.Refused(ConnectRejection.KIND_MISMATCH), onWater)
    }

    @Test
    fun `releasing over empty board cancels without a message`() {
        val gesture = interaction.press(at(outA), scale = 1f)

        assertEquals(BoardOutcome.None, interaction.release(gesture, Offset(1000f, 1000f), 1f))
        // Back on the port it started from is no connection either.
        assertEquals(BoardOutcome.None, interaction.release(gesture, at(outA), 1f))
    }

    @Test
    fun `a press on an element body moves it, and release is one MoveElement at the drop`() {
        val pressed = interaction.press(Offset(200f, 0f), scale = 1f)
        val dragged = interaction.drag(pressed, Offset(300f, 100f), scale = 1f)

        assertEquals(BoardGesture.Moving("c", grab = Offset.Zero, at = Offset(200f, 0f)), pressed)
        assertEquals(BoardGesture.Moving("c", grab = Offset.Zero, at = Offset(300f, 100f)), dragged)
        assertEquals(
            BoardOutcome.Act(ElectricityEditorAction.MoveElement("c", 300f, 100f)),
            interaction.release(dragged, Offset(300f, 100f), scale = 1f),
        )
    }

    @Test
    fun `the grab point is kept, so the element does not jump to the finger`() {
        // 10 from the centre and 23 from the output below it: the centre is nearer.
        val pressed = interaction.press(Offset(208f, 6f), scale = 1f)
        val dragged = interaction.drag(pressed, Offset(308f, 106f), scale = 1f)

        assertEquals(BoardGesture.Moving("c", Offset(8f, 6f), Offset(300f, 100f)), dragged)
        assertEquals(
            BoardOutcome.Act(ElectricityEditorAction.MoveElement("c", 300f, 100f)),
            interaction.release(dragged, Offset(308f, 106f), scale = 1f),
        )
    }

    @Test
    fun `inside a node a press nearer a port than the centre connects`() {
        // 20 below the centre: 8 from the output on the rim, 20 from the centre.
        val gesture = interaction.press(Offset(200f, 20f), scale = 1f)

        assertIs<BoardGesture.Connecting>(gesture)
        assertEquals(PortRef("c", "Power Out"), gesture.from)
    }

    /** The board in simulation mode: ports neither connect nor take taps. */
    private val simulating = BoardInteraction(plan, catalog, connectable = false)

    /** A point in [ref]'s touch reach, [by] units outside its element's node. */
    private fun beyond(ref: PortRef, by: Float = 15f): Offset {
        val element = plan.elements.first { it.id == ref.elementId }
        val outward = at(ref) - Offset(element.x, element.y)
        return at(ref) + outward / outward.getDistance() * by
    }

    @Test
    fun `a press on a port does not connect when the board is not connectable`() {
        // Inside the node, nearer the output than the centre: the body moves instead.
        val inside = simulating.press(Offset(200f, 20f), scale = 1f)
        assertIs<BoardGesture.Moving>(inside)
        assertEquals("c", inside.id)
        // In the port's reach but off the node: the board pans.
        assertEquals(BoardGesture.Panning, simulating.press(beyond(outA), scale = 1f))
    }

    @Test
    fun `a tap on a port selects nothing when not connectable`() {
        assertEquals(
            BoardOutcome.Select(EditorSelection.Element("s")),
            interaction.tap(beyond(outA), scale = 1f, wireMode = false),
        )
        assertEquals(
            BoardOutcome.Select(EditorSelection.None),
            simulating.tap(beyond(outA), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `a hold on a port still names it when not connectable`() {
        assertEquals(
            BoardHold.Port(outA),
            simulating.hold(at(outA), scale = 1f, wireMode = false),
        )
        assertEquals(
            BoardHold.Port(outA),
            simulating.hold(beyond(outA), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `a hold on a body holds nothing when not connectable, so a slow tap still acts`() {
        val body = Offset(source.x, source.y)
        assertEquals(null, simulating.hold(body, scale = 1f, wireMode = false))
    }

    @Test
    fun `a press on empty board pans`() {
        assertEquals(BoardGesture.Panning, interaction.press(Offset(-500f, -500f), scale = 1f))
    }

    @Test
    fun `a drag over a lit port hovers it`() {
        val gesture = interaction.press(at(outA), scale = 1f)

        val overLit = interaction.drag(gesture, at(consumerIn), scale = 1f)
        val overTaken = interaction.drag(gesture, at(PortRef("c2", "Power In")), scale = 1f)

        assertEquals(consumerIn, (overLit as BoardGesture.Connecting).hover)
        assertEquals(null, (overTaken as BoardGesture.Connecting).hover)
    }

    @Test
    fun `a tap selects an element, else a wire, else clears the selection`() {
        val wireMiddle = wireCurve(plan, catalog, taken)!!.point(0.5f)

        assertEquals(
            BoardOutcome.Select(EditorSelection.Element("c")),
            interaction.tap(Offset(200f, 0f), scale = 1f, wireMode = false),
        )
        assertEquals(
            BoardOutcome.Select(EditorSelection.Wire("w1")),
            interaction.tap(wireMiddle, scale = 1f, wireMode = false),
        )
        assertEquals(
            BoardOutcome.Select(EditorSelection.None),
            interaction.tap(Offset(-500f, -500f), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `in wire mode a tap on a port is TapPort`() {
        assertEquals(
            BoardOutcome.Act(ElectricityEditorAction.TapPort(outA)),
            interaction.tap(at(outA), scale = 1f, wireMode = true),
        )
        // Outside wire mode the same tap selects the part the port is on.
        assertEquals(
            BoardOutcome.Select(EditorSelection.Element("s")),
            interaction.tap(at(outA), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `the overlay shows the dragged element or the connection being drawn`() {
        val moving = BoardGesture.Moving("c", Offset(8f, 6f), Offset(300f, 100f))
        val connecting = interaction.drag(interaction.press(at(outA), 1f), at(consumerIn), 1f)

        assertEquals(BoardOverlay(moving = "c" to Offset(300f, 100f)), interaction.overlay(moving))
        assertEquals(
            BoardOverlay(
                connectFrom = at(outA),
                connectTo = at(consumerIn),
                lit = persistentSetOf(consumerIn),
                hover = consumerIn,
                named = consumerIn,
            ),
            interaction.overlay(connecting),
        )
        assertEquals(BoardOverlay.None, interaction.overlay(BoardGesture.Panning))
    }

    @Test
    fun `a hold on a port names it`() {
        assertEquals(
            BoardHold.Port(outA),
            interaction.hold(at(outA), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `a hold on a node's body holds the element`() {
        assertEquals(
            BoardHold.Element("s"),
            interaction.hold(Offset(source.x, source.y), scale = 1f, wireMode = false),
        )
    }

    @Test
    fun `a hold on a wire holds the wire, in wire mode too`() {
        val wireMiddle = wireCurve(plan, catalog, taken)!!.point(0.5f)

        assertEquals(
            BoardHold.Wire("w1"),
            interaction.hold(wireMiddle, scale = 1f, wireMode = false),
        )
        assertEquals(
            BoardHold.Wire("w1"),
            interaction.hold(wireMiddle, scale = 1f, wireMode = true),
        )
    }

    @Test
    fun `a hold on empty board names nothing`() {
        assertNull(interaction.hold(Offset(-500f, -500f), scale = 1f, wireMode = false))
    }

    @Test
    fun `while wiring, the lit port under the finger is named`() {
        val dragged = interaction.drag(interaction.press(at(outA), 1f), at(consumerIn), 1f)

        assertEquals(consumerIn, interaction.overlay(dragged).named)
    }

    @Test
    fun `a hold in wire mode names the port and releases to nothing`() {
        assertEquals(
            BoardHold.Port(outA),
            interaction.hold(at(outA), scale = 1f, wireMode = true),
        )
        assertEquals(BoardOutcome.None, interaction.release(BoardGesture.Idle, at(outA), 1f))
    }

    @Test
    fun `in wire mode a hold names the port a tap there would tap`() {
        // Zoomed out, a port's 24 dp reach covers its node: nearer the centre, a press moves
        // the node, but a wire-mode tap still taps the port.
        val centre = Offset(consumer.x, consumer.y)
        val inside = centre + (at(consumerIn) - centre) * 0.3f

        assertEquals(
            BoardOutcome.Act(ElectricityEditorAction.TapPort(consumerIn)),
            interaction.tap(inside, scale = 0.5f, wireMode = true),
        )
        assertEquals(
            BoardHold.Port(consumerIn),
            interaction.hold(inside, scale = 0.5f, wireMode = true),
        )
        assertEquals(
            BoardHold.Element("c"),
            interaction.hold(inside, scale = 0.5f, wireMode = false),
        )
    }

    @Test
    fun `in wire mode a hold off every port's reach holds the element`() {
        assertEquals(
            BoardHold.Element("s"),
            interaction.hold(Offset(source.x, source.y), scale = 1f, wireMode = true),
        )
    }

    @Test
    fun `a port's position is where the board draws it`() {
        assertEquals(at(consumerIn), interaction.position(consumerIn))
    }
}
