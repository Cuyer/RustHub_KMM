package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.WireColor

sealed interface ElectricityEditorAction {
    // Elements
    data class AddElement(val shortName: String, val x: Float, val y: Float) :
        ElectricityEditorAction

    /** Sent once, at the drop; the live drag stays in the board (Ruling 21). */
    data class MoveElement(val id: String, val x: Float, val y: Float) : ElectricityEditorAction
    data class DeleteElement(val id: String) : ElectricityEditorAction
    data class DuplicateElement(val id: String) : ElectricityEditorAction
    data class UpdateSettings(val id: String, val settings: ElementSettings) :
        ElectricityEditorAction

    // Wires
    data class Connect(val a: PortRef, val b: PortRef) : ElectricityEditorAction
    data class TapPort(val port: PortRef) : ElectricityEditorAction

    /** A connection the board refused itself (a drag released on the wrong port). */
    data class Refused(val reason: ConnectRejection) : ElectricityEditorAction
    data class DeleteWire(val id: String) : ElectricityEditorAction
    data class SetWireColor(val id: String, val color: WireColor?) : ElectricityEditorAction

    // Plan
    data class SetStartHour(val hour: Double) : ElectricityEditorAction
    data object Undo : ElectricityEditorAction
    data object Redo : ElectricityEditorAction
    data class Rename(val name: String) : ElectricityEditorAction
    data object Duplicate : ElectricityEditorAction
    data object Delete : ElectricityEditorAction

    // Board
    data class Select(val selection: EditorSelection) : ElectricityEditorAction
    data object ToggleWireMode : ElectricityEditorAction
    data object FitToView : ElectricityEditorAction
    data class FocusProblem(val problem: PlanProblem) : ElectricityEditorAction
    data object FocusConsumed : ElectricityEditorAction
    data object RejectionShown : ElectricityEditorAction

    // Lifecycle
    /** The app went to the background: save now rather than in 600 ms. */
    data object Stop : ElectricityEditorAction
    data object NavigateUp : ElectricityEditorAction
}
