package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable

/**
 * What the editor shows for a plan in edit mode: the plan run a moment from its start time,
 * and the problems found in that run (doc §10.1).
 */
@Immutable
data class PlanReadings(
    val snapshot: SimulationSnapshot,
    val problems: List<PlanProblem>,
)
