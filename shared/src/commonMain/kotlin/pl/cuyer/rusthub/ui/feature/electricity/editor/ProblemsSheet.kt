package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.electricity_problem_input_unconnected
import pl.cuyer.rusthub.electricity_problem_invalid_wire
import pl.cuyer.rusthub.electricity_problem_no_fluid_source
import pl.cuyer.rusthub.electricity_problem_non_root_source
import pl.cuyer.rusthub.electricity_problem_not_working
import pl.cuyer.rusthub.electricity_problem_underpowered
import pl.cuyer.rusthub.electricity_problem_unknown_element
import pl.cuyer.rusthub.electricity_problem_unknown_port
import pl.cuyer.rusthub.electricity_reject_direction
import pl.cuyer.rusthub.electricity_reject_kind
import pl.cuyer.rusthub.electricity_reject_taken
import pl.cuyer.rusthub.electricity_reject_unknown_port
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectRejection
import pl.cuyer.rusthub.ui.designsystem.AppListItem
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_problem_conveyor_no_source
import pl.cuyer.rusthub.electricity_problem_conveyor_no_destination
import pl.cuyer.rusthub.electricity_problem_lists_missing

/** One row of the Problems sheet: what has the problem, named as the board names it. */
@Immutable
internal data class ProblemRow(val problem: PlanProblem, val subject: String)

internal fun PlanProblemType.message(): StringResource = when (this) {
    PlanProblemType.UNKNOWN_ELEMENT -> SharedRes.strings.electricity_problem_unknown_element
    PlanProblemType.UNKNOWN_PORT -> SharedRes.strings.electricity_problem_unknown_port
    PlanProblemType.INVALID_WIRE -> SharedRes.strings.electricity_problem_invalid_wire
    PlanProblemType.INPUT_UNCONNECTED -> SharedRes.strings.electricity_problem_input_unconnected
    PlanProblemType.UNDERPOWERED -> SharedRes.strings.electricity_problem_underpowered
    PlanProblemType.NON_ROOT_SOURCE -> SharedRes.strings.electricity_problem_non_root_source
    PlanProblemType.NO_FLUID_SOURCE -> SharedRes.strings.electricity_problem_no_fluid_source
    PlanProblemType.NOT_WORKING -> SharedRes.strings.electricity_problem_not_working
    PlanProblemType.CONVEYOR_NO_SOURCE ->
        SharedRes.strings.electricity_problem_conveyor_no_source
    PlanProblemType.CONVEYOR_NO_DESTINATION ->
        SharedRes.strings.electricity_problem_conveyor_no_destination
    PlanProblemType.LISTS_MISSING -> SharedRes.strings.electricity_problem_lists_missing
}

internal fun ConnectRejection.message(): StringResource = when (this) {
    ConnectRejection.KIND_MISMATCH -> SharedRes.strings.electricity_reject_kind
    ConnectRejection.NOT_OUTPUT_TO_INPUT -> SharedRes.strings.electricity_reject_direction
    ConnectRejection.PORT_TAKEN -> SharedRes.strings.electricity_reject_taken
    ConnectRejection.UNKNOWN_PORT -> SharedRes.strings.electricity_reject_unknown_port
}

/** Every problem with its message; a tap brings what has it into view. */
@Composable
internal fun ProblemsSheet(
    rows: ImmutableList<ProblemRow>,
    onFocus: (PlanProblem) -> Unit,
    modifier: Modifier = Modifier,
    fillHeight: Boolean = false,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (fillHeight) {
                    Modifier.fillMaxHeight()
                } else {
                    Modifier.heightIn(max = ProblemsMaxHeight)
                },
            ),
        contentPadding = PaddingValues(bottom = spacing.medium),
    ) {
        items(rows) { row ->
            AppListItem(
                onClick = { onFocus(row.problem) },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                supportingContent = { Text(text = stringResource(row.problem.type.message())) },
            ) {
                Text(text = row.subject, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private val ProblemsMaxHeight = 360.dp
