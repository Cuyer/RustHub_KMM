package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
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
        val lit: ImmutableSet<PortRef>,
        val hover: PortRef?,
    ) : BoardGesture
}

/** What a long press holds: a port it names, or an element or a wire whose menu it opens. */
sealed interface BoardHold {
    data class Port(val ref: PortRef) : BoardHold

    data class Element(val id: String) : BoardHold

    data class Wire(val id: String) : BoardHold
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
 *
 * A board that is not [connectable] (simulation mode) takes no edits through its ports: a press
 * there moves the element under it or pans, a tap there is a tap on whatever lies under it,
 * and a hold names the port and nothing else, so a slow tap on a part still acts.
 */
class BoardInteraction(
    private val plan: ElectricityPlan,
    private val catalog: Map<String, ElectricityComponent>,
    private val connectable: Boolean = true,
) {

    /**
     * A press past the touch slop: a port starts a connection, an element's body moves it,
     * and empty board pans. Inside a node the nearer of a port and the centre wins, so the
     * body stays grabbable although every port reaches 24 dp around itself.
     */
    fun press(at: Offset, scale: Float): BoardGesture {
        if (connectable) {
            grabbedPort(at, scale)?.let { port ->
                return BoardGesture.Connecting(
                    from = port,
                    at = at,
                    lit = litFrom(port).toImmutableSet(),
                    hover = null,
                )
            }
        }
        val element = hitElement(plan, at)?.let(::elementById) ?: return BoardGesture.Panning
        val centre = Offset(element.x, element.y)
        return BoardGesture.Moving(id = element.id, grab = at - centre, at = centre)
    }

    /**
     * What a long press holds. In wire mode the port a tap there would tap, else the element or
     * the wire under the finger. Otherwise what a press there would take: the port a wire would
     * start from, the element that would move, or on bare board the wire under the finger.
     * A board that is not connectable holds only the port, to name it.
     */
    fun hold(at: Offset, scale: Float, wireMode: Boolean): BoardHold? {
        if (wireMode) {
            hitPort(plan, catalog, at, scale)?.let { return BoardHold.Port(it) }
            hitElement(plan, at)?.let { return BoardHold.Element(it) }
        } else {
            grabbedPort(at, scale)?.let { return BoardHold.Port(it) }
            if (!connectable) return null
            hitElement(plan, at)?.let { return BoardHold.Element(it) }
        }
        return hitWire(plan, catalog, at, scale)?.let { BoardHold.Wire(it) }
    }

    /** The port a press at [at] takes: inside a node only when nearer than its centre. */
    private fun grabbedPort(at: Offset, scale: Float): PortRef? {
        val port = hitPort(plan, catalog, at, scale) ?: return null
        val element = hitElement(plan, at)?.let(::elementById)
        return port.takeIf { element == null || distance(port, at) < distance(element, at) }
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
        val port = if (connectable) hitPort(plan, catalog, at, scale) else null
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
            connectFromInput = direction(gesture.from) == PortDirection.INPUT,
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
