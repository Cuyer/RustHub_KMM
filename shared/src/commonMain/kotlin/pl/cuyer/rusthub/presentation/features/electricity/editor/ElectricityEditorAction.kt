package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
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

    /** The container sheet's "Add": [amount] of [item] into container [id]'s start contents. */
    data class AddContainerItems(val id: String, val item: String, val amount: Int) :
        ElectricityEditorAction

    /** The container sheet's "Fill": whole stacks of [item] into every slot that takes it. */
    data class FillContainer(val id: String, val item: String) : ElectricityEditorAction

    /** Builds a ready-made circuit right of the plan, as one undo step (doc §10.12). */
    data class InsertCircuit(val circuitId: String) : ElectricityEditorAction

    /** The Industrial tab's "Try again": downloads the storage lists (doc §10.13). */
    data object RetryStorageLists : ElectricityEditorAction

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

    /** Removes every part and wire, as one undo step; the plan and its name stay. */
    data object Clear : ElectricityEditorAction
    data object Delete : ElectricityEditorAction

    // Board
    data class Select(val selection: EditorSelection) : ElectricityEditorAction
    data object ToggleWireMode : ElectricityEditorAction
    data object FitToView : ElectricityEditorAction
    data class FocusProblem(val problem: PlanProblem) : ElectricityEditorAction
    data object FocusConsumed : ElectricityEditorAction
    data object RejectionShown : ElectricityEditorAction

    // Simulation mode (doc §10.9)
    data object StartSimulation : ElectricityEditorAction
    data object EndSimulation : ElectricityEditorAction

    /** A frame tick of [realSeconds] real time; a tick never counts more than half a second. */
    data class SimulationTick(val realSeconds: Double) : ElectricityEditorAction
    data class SetSpeed(val speed: SimulationSpeed) : ElectricityEditorAction
    data object TogglePause : ElectricityEditorAction

    /** One game second, while paused. */
    data object StepSimulation : ElectricityEditorAction
    data object RestartSimulation : ElectricityEditorAction
    data class SetRain(val raining: Boolean) : ElectricityEditorAction

    /** A tap on an element in simulation mode: a toggle or a press, as the part takes. */
    data class PlayerTap(val elementId: String) : ElectricityEditorAction
    data object ToggleSimulationPanel : ElectricityEditorAction

    // Guided tour (doc §10.11)
    /** "Show guide" in the plan menu: the editor tour again, seen or not. */
    data object ShowTour : ElectricityEditorAction

    /** The requested tour's first step is on screen. */
    data object TourShown : ElectricityEditorAction

    /** The player went through the tour, or [skipped] it. */
    data class TourFinished(val skipped: Boolean) : ElectricityEditorAction

    // Lifecycle
    /** The app went to the background: save now rather than in 600 ms. */
    data object Stop : ElectricityEditorAction
    data object NavigateUp : ElectricityEditorAction
}
