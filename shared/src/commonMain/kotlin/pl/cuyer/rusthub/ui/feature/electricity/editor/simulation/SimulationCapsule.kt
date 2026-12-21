package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.electricity_simulation_expand
import pl.cuyer.rusthub.electricity_simulation_speed
import pl.cuyer.rusthub.electricity_verdict_short_lasts
import pl.cuyer.rusthub.electricity_verdict_short_runs_out
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationUiState
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_verdict_short_at

/**
 * The folded panel (sim-mode.html variant 2): the clock, play or pause, the speed (a tap moves
 * to the next), the power balance, the battery and the short verdict, and a chevron back up.
 */
@Composable
internal fun SimulationCapsule(
    simulation: SimulationUiState,
    totals: PlanTotals?,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = capsuleSummary(
        totals = totals ?: PlanTotals(),
        verdict = simulation.verdict,
        verdictHour = simulation.verdictHour,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.small, vertical = spacing.xsmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        SimulationClockText(simulation, large = false)
        PlayPauseButton(paused = simulation.paused, onAction = onAction)
        val speedName = stringResource(SharedRes.strings.electricity_simulation_speed)
        val speedText = speedLabel(simulation.speed)
        TextButton(
            onClick = { onAction(ElectricityEditorAction.SetSpeed(next(simulation.speed))) },
            modifier = Modifier.semantics { contentDescription = "$speedName, $speedText" },
        ) {
            Text(text = speedText, maxLines = 1)
        }
        Text(
            text = listOfNotNull(summary.balance, summary.battery).joinToString("  "),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
        Text(
            text = when (val verdict = summary.verdict) {
                is ShortVerdict.RunsOut -> stringResource(
                    SharedRes.strings.electricity_verdict_short_runs_out,
                    verdict.time,
                )
                ShortVerdict.Lasts -> stringResource(
                    SharedRes.strings.electricity_verdict_short_lasts,
                )
                is ShortVerdict.At -> stringResource(
                    SharedRes.strings.electricity_verdict_short_at,
                    verdict.time,
                )
                null -> ""
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(
            onClick = { onAction(ElectricityEditorAction.ToggleSimulationPanel) },
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Filled.ExpandLess,
                contentDescription = stringResource(
                    SharedRes.strings.electricity_simulation_expand,
                ),
            )
        }
    }
}

private fun next(speed: SimulationSpeed): SimulationSpeed =
    SimulationSpeed.entries[(speed.ordinal + 1) % SimulationSpeed.entries.size]
