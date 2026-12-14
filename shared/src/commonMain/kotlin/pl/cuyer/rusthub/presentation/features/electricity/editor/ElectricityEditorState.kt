package pl.cuyer.rusthub.presentation.features.electricity.editor

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings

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
    val catalog: Map<String, ElectricityComponent> = emptyMap(),
    val palette: List<PaletteEntry> = emptyList(),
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
    /** The rules the readings use, with their overrides: the element sheet's ranges. */
    val rules: ElectricityRules = ElectricityRules.Default,
)
