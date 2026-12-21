package pl.cuyer.rusthub.presentation.features.electricity.editor

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElectricityTour
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationClock
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastVerdict
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.SimulationChart
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ItemToken
import pl.cuyer.rusthub.domain.model.electricity.ItemAmount
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType

/** Whether the plan could be opened, and if not, why (docs/electricity-planner.md §10). */
enum class EditorStatus { LOADING, READY, NEWER_SCHEMA, UNREADABLE, MISSING }

@Immutable
sealed interface EditorSelection {
    @Immutable
    data object None : EditorSelection

    @Immutable
    data class Element(val id: String) : EditorSelection

    @Immutable
    data class Wire(val id: String) : EditorSelection
}

@Immutable
data class ElectricityEditorState(
    val status: EditorStatus = EditorStatus.LOADING,
    val plan: ElectricityPlan? = null,
    /** The cached catalog by short name. */
    val catalog: ImmutableMap<String, ElectricityComponent> = persistentMapOf(),
    val palette: ImmutableList<PaletteEntry> = persistentListOf(),
    /** The storage lists: containers and items, for the industrial sheets (doc §10.13). */
    val storage: StorageCatalog = StorageCatalog.Empty,
    /** Lags an edit by a moment, and a move never changes it. */
    val readings: PlanReadings? = null,
    val selection: EditorSelection = EditorSelection.None,
    val wireMode: Boolean = false,
    /** The first port tapped in wire mode, waiting for its other end. */
    val pendingPort: PortRef? = null,
    /** Why the last connection was refused, until the board has shown it. */
    val rejection: ConnectRejection? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** An element the board should bring into view, until it has. */
    val focusElementId: String? = null,
    /** Counts "fit the plan to the screen" requests; the board acts on each change. */
    val fitRequest: Int = 0,
    /** What the latest fit request fits: these elements, or the whole plan when empty. */
    val fitElementIds: ImmutableSet<String> = persistentSetOf(),
    /** The rules the readings use: the element sheet's ranges. */
    val rules: ElectricityRules = ElectricityRules.Default,
    /** Simulation mode's run, null in edit mode. */
    val simulation: SimulationUiState? = null,
    /** The player changed the plan or ran a simulation since the editor opened. */
    val engaged: Boolean = false,
    /** The guided tour the screen should run now, until it reports it finished. */
    val tour: ElectricityTour? = null,
)

/** Simulation mode (doc §10.9): the live run's controls, clock, forecast and log. */
@Immutable
data class SimulationUiState(
    val speed: SimulationSpeed = SimulationSpeed.X10,
    val paused: Boolean = false,
    val raining: Boolean = false,
    val clock: SimulationClock,
    val panelExpanded: Boolean = true,
    /** What a tap does on each part that takes a player action. */
    val actionKinds: ImmutableMap<String, PlayerActionKind>,
    /** Null for a plan without batteries or water containers. */
    val chart: SimulationChart? = null,
    val verdict: ForecastVerdict? = null,
    /** The hour of day [verdict] names, on the run's clock. */
    val verdictHour: Double? = null,
    /** A forecast is being made; never set for a plan without a store. */
    val forecasting: Boolean = false,
    /** Newest first, at most [SIMULATION_LOG_LIMIT]. */
    val log: ImmutableList<SimulationLogEntry> = persistentListOf(),
    /** Industrial pipes whose conveyor moved items in its last run: they show a flow. */
    val activePipes: ImmutableSet<String> = persistentSetOf(),
    /** Items on their way along the pipes, oldest first (doc §10.13). */
    val tokens: ImmutableList<ItemToken> = persistentListOf(),
)

/** One event of the run's log with the hour of day it happened at. */
@Immutable
data class SimulationLogEntry(
    val event: SimulationEvent,
    val hourOfDay: Double,
    /** Unique within the editor, newer entries higher: the log list's key. */
    val id: Long,
    /** A conveyor run's moves by item ([SimulationEventType.MOVED]); empty for any other. */
    val moved: ImmutableList<ItemAmount> = persistentListOf(),
)

const val SIMULATION_LOG_LIMIT = 200
