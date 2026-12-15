package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectRejection
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef

/** What a finger on the board is doing; positions in board units. */
sealed interface BoardGesture {
    data object Idle : BoardGesture

    data object Panning : BoardGesture

    /** [grab] is the finger's offset from the centre at the press; [at] the live centre. */
    data class Moving(val id: String, val grab: Offset, val at: Offset) : BoardGesture

    /** [at] is the finger; [lit] the ports [from] may connect to; [hover] the lit one under it. */
    data class Connecting(
        val from: PortRef,
        val at: Offset,
        val lit: Set<PortRef>,
        val hover: PortRef?,
    ) : BoardGesture
}

/** What a finished gesture asks of the editor. */
sealed interface BoardOutcome {
    data object None : BoardOutcome

    data class Select(val selection: EditorSelection) : BoardOutcome

    data class Act(val action: ElectricityEditorAction) : BoardOutcome

    data class Refused(val reason: ConnectRejection) : BoardOutcome
}

/**
 * The board's gestures as pure functions of the plan, built on the geometry's hit tests; the
 * pointer code (`boardGestures`) only feeds it board positions.
 */
class BoardInteraction(
    private val plan: ElectricityPlan,
    private val catalog: Map<String, ElectricityComponent>,
) {

    /**
     * A press past the touch slop: a port starts a connection, an element's body moves it,
     * and empty board pans. Inside a node the nearer of a port and the centre wins, so the
     * body stays grabbable although every port reaches 24 dp around itself.
     */
    fun press(at: Offset, scale: Float): BoardGesture {
        val port = hitPort(plan, catalog, at, scale)
        val element = hitElement(plan, at)?.let(::elementById)
        if (port != null && (element == null || distance(port, at) < distance(element, at))) {
            return BoardGesture.Connecting(from = port, at = at, lit = litFrom(port), hover = null)
        }
        if (element != null) {
            val centre = Offset(element.x, element.y)
            return BoardGesture.Moving(id = element.id, grab = at - centre, at = centre)
        }
        return BoardGesture.Panning
    }

    /**
     * The port a long press names: the one its release would otherwise act on. In wire mode
     * that is the port a tap there would tap; else the one a press would start a wire from,
     * so a hold on a node's body (nearer its centre than any port) or empty board names none.
     */
    fun hold(at: Offset, scale: Float, wireMode: Boolean): PortRef? = if (wireMode) {
        hitPort(plan, catalog, at, scale)
    } else {
        (press(at, scale) as? BoardGesture.Connecting)?.from
    }

    fun drag(gesture: BoardGesture, at: Offset, scale: Float): BoardGesture = when (gesture) {
        is BoardGesture.Moving -> gesture.copy(at = at - gesture.grab)
        is BoardGesture.Connecting -> gesture.copy(
            at = at,
            hover = hitPort(plan, catalog, at, scale)?.takeIf { it in gesture.lit },
        )
        BoardGesture.Idle, BoardGesture.Panning -> gesture
    }

    /** A move ends in one MoveElement at the drop; a connection on a port, or nothing. */
    fun release(gesture: BoardGesture, at: Offset, scale: Float): BoardOutcome = when (gesture) {
        is BoardGesture.Moving -> {
            val centre = at - gesture.grab
            BoardOutcome.Act(ElectricityEditorAction.MoveElement(gesture.id, centre.x, centre.y))
        }
        is BoardGesture.Connecting -> connect(gesture.from, hitPort(plan, catalog, at, scale))
        BoardGesture.Idle, BoardGesture.Panning -> BoardOutcome.None
    }

    /**
     * A tap under the touch slop: in wire mode a port is tapped; else an element (its body or
     * a port on it) is selected, else a wire, else the selection is cleared.
     */
    fun tap(at: Offset, scale: Float, wireMode: Boolean): BoardOutcome {
        val port = hitPort(plan, catalog, at, scale)
        if (wireMode && port != null) {
            return BoardOutcome.Act(ElectricityEditorAction.TapPort(port))
        }
        val element = hitElement(plan, at) ?: port?.elementId
        if (element != null) return BoardOutcome.Select(EditorSelection.Element(element))
        val wire = hitWire(plan, catalog, at, scale)
        if (wire != null) return BoardOutcome.Select(EditorSelection.Wire(wire))
        return BoardOutcome.Select(EditorSelection.None)
    }

    /** What the board draws over the plan while [gesture] lasts. */
    fun overlay(gesture: BoardGesture): BoardOverlay = when (gesture) {
        is BoardGesture.Moving -> BoardOverlay(moving = gesture.id to gesture.at)
        is BoardGesture.Connecting -> BoardOverlay(
            connectFrom = position(gesture.from),
            connectTo = gesture.at,
            lit = gesture.lit,
            hover = gesture.hover,
            named = gesture.hover,
        )
        BoardGesture.Idle, BoardGesture.Panning -> BoardOverlay.None
    }

    private fun connect(from: PortRef, to: PortRef?): BoardOutcome {
        if (to == null || to == from) return BoardOutcome.None
        val refusal = PlanEdits.check(plan, catalog, from, to)
        if (refusal != null) return BoardOutcome.Refused(refusal)
        val fromOutput = direction(from) == PortDirection.OUTPUT
        val (output, input) = if (fromOutput) from to to else to to from
        return BoardOutcome.Act(ElectricityEditorAction.Connect(output, input))
    }

    /** Every port a wire from [from] could end on now. */
    private fun litFrom(from: PortRef): Set<PortRef> = buildSet {
        for (element in plan.elements) {
            val component = catalog[element.shortName] ?: continue
            for (port in component.ports) {
                val ref = PortRef(element.id, port.name)
                if (PlanEdits.check(plan, catalog, from, ref) == null) add(ref)
            }
        }
    }

    private fun elementById(id: String): PlacedElement? = plan.elements.firstOrNull { it.id == id }

    /** Where [ref] sits on the board, or null for a port the plan or catalog lacks. */
    fun position(ref: PortRef): Offset? {
        val element = elementById(ref.elementId) ?: return null
        val component = catalog[element.shortName] ?: return null
        val port = component.ports.firstOrNull { it.name == ref.port } ?: return null
        return portPosition(element, component, port)
    }

    private fun direction(ref: PortRef): PortDirection? {
        val element = elementById(ref.elementId) ?: return null
        return catalog[element.shortName]?.ports?.firstOrNull { it.name == ref.port }?.direction
    }

    private fun distance(port: PortRef, at: Offset): Float =
        position(port)?.let { (it - at).getDistance() } ?: Float.MAX_VALUE

    private fun distance(element: PlacedElement, at: Offset): Float =
        (Offset(element.x, element.y) - at).getDistance()
}
