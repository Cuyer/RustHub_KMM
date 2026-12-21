package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableMap
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.electricity_simulation_collapse
import pl.cuyer.rusthub.electricity_simulation_day
import pl.cuyer.rusthub.electricity_simulation_daytime
import pl.cuyer.rusthub.electricity_simulation_log
import pl.cuyer.rusthub.electricity_simulation_night
import pl.cuyer.rusthub.electricity_simulation_pause
import pl.cuyer.rusthub.electricity_simulation_play
import pl.cuyer.rusthub.electricity_simulation_rain
import pl.cuyer.rusthub.electricity_simulation_restart
import pl.cuyer.rusthub.electricity_simulation_speed
import pl.cuyer.rusthub.electricity_simulation_step
import pl.cuyer.rusthub.electricity_unknown_element
import pl.cuyer.rusthub.electricity_verdict_lasts
import pl.cuyer.rusthub.electricity_verdict_runs_dry
import pl.cuyer.rusthub.electricity_verdict_runs_flat
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationLogEntry
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationUiState
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastVerdict
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.StoreKind
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.eventText
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.feature.electricity.editor.formatClock
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.LocalEditorTour
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.TourStep
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.tourTarget
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_verdict_container_full
import pl.cuyer.rusthub.electricity_verdict_container_empty
import pl.cuyer.rusthub.electricity_verdict_limit
import pl.cuyer.rusthub.ui.feature.electricity.editor.filterName
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.electricity_verdict_goes_out_full
import pl.cuyer.rusthub.electricity_verdict_out_of_wood

/**
 * The simulation panel (doc §4, sim-mode.html variant 1): the clock, ↺ / play-pause / step
 * with the rain switch, the speeds, the chart, the verdict and the last event with the log.
 * [collapsible] panels (phones) show a chevron that folds them into the capsule.
 *
 * The clock and the controls row stay put; the rest scrolls on its own when [modifier] gives
 * the panel less height than it needs. A panel that scrolled as a whole took its chevron and
 * controls with it, which read as the screen's top bar coming loose.
 */
@Composable
internal fun SimulationPanel(
    simulation: SimulationUiState,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    collapsible: Boolean,
    onAction: (ElectricityEditorAction) -> Unit,
    onOpenLog: () -> Unit,
    modifier: Modifier = Modifier,
    storage: StorageCatalog = StorageCatalog.Empty,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.medium, vertical = spacing.small),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SimulationClockText(simulation, large = true, modifier = Modifier.weight(1f))
            if (collapsible) {
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.ToggleSimulationPanel) },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.tourTarget(LocalEditorTour.current, TourStep.COLLAPSE),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = stringResource(
                            SharedRes.strings.electricity_simulation_collapse,
                        ),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SimulationControls(simulation, onAction)
            Spacer(modifier = Modifier.weight(1f))
            RainToggle(simulation.raining, onAction)
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            SimulationBody(simulation, plan, catalog, onAction, onOpenLog, storage)
        }
    }
}

/** The part under the pinned header: the speeds, the chart, the verdict and the last event. */
@Composable
private fun SimulationBody(
    simulation: SimulationUiState,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    onAction: (ElectricityEditorAction) -> Unit,
    onOpenLog: () -> Unit,
    storage: StorageCatalog,
) {
    SpeedGroup(simulation.speed, onAction)
    simulation.chart?.let { chart ->
        SimulationChartCanvas(
            chart = chart,
            forecasting = simulation.forecasting,
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .tourTarget(LocalEditorTour.current, TourStep.CHART),
        )
    }
    val verdict = simulation.verdict
    val hour = simulation.verdictHour
    if (verdict != null && hour != null) {
        Text(
            text = verdictText(verdict, hour, plan, catalog, storage),
            style = MaterialTheme.typography.bodyMedium,
            // Read out when the forecast changes its word, not on every tick.
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = simulation.log.firstOrNull()
                ?.let { logLine(it, plan, catalog, storage) }
                .orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onOpenLog) {
            Text(text = stringResource(SharedRes.strings.electricity_simulation_log))
        }
    }
}

/** "22:15", a sun or a moon, and "day 2"; not announced on every tick. */
@Composable
internal fun SimulationClockText(
    simulation: SimulationUiState,
    large: Boolean,
    modifier: Modifier = Modifier,
) {
    val clock = simulation.clock
    val time = formatClock(clock.hourOfDay)
    val dayText = stringResource(SharedRes.strings.electricity_simulation_day, clock.day)
    val period = stringResource(
        if (clock.night) {
            SharedRes.strings.electricity_simulation_night
        } else {
            SharedRes.strings.electricity_simulation_daytime
        },
    )
    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "$time, $period, $dayText"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = time,
            style = if (large) {
                MaterialTheme.typography.headlineMedium
            } else {
                MaterialTheme.typography.titleMedium
            },
        )
        Icon(
            imageVector = if (clock.night) Icons.Filled.NightsStay else Icons.Filled.WbSunny,
            contentDescription = null,
            modifier = Modifier.size(if (large) 20.dp else 16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (large) {
            Text(
                text = dayText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** ↺, play or pause, and step, which works only while paused. */
@Composable
private fun SimulationControls(
    simulation: SimulationUiState,
    onAction: (ElectricityEditorAction) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        IconButton(
            onClick = { onAction(ElectricityEditorAction.RestartSimulation) },
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Filled.Replay,
                contentDescription = stringResource(
                    SharedRes.strings.electricity_simulation_restart,
                ),
            )
        }
        PlayPauseButton(paused = simulation.paused, onAction = onAction)
        IconButton(
            onClick = { onAction(ElectricityEditorAction.StepSimulation) },
            enabled = simulation.paused,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(
                    SharedRes.strings.electricity_simulation_step,
                ),
            )
        }
    }
}

@Composable
internal fun PlayPauseButton(
    paused: Boolean,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledIconButton(
        onClick = { onAction(ElectricityEditorAction.TogglePause) },
        shapes = IconButtonDefaults.shapes(),
        modifier = modifier,
    ) {
        Icon(
            imageVector = if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
            contentDescription = stringResource(
                if (paused) {
                    SharedRes.strings.electricity_simulation_play
                } else {
                    SharedRes.strings.electricity_simulation_pause
                },
            ),
        )
    }
}

/** 1× / 10× / 60× / 1 h/s as one connected group that reads as a selection. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeedGroup(speed: SimulationSpeed, onAction: (ElectricityEditorAction) -> Unit) {
    val label = stringResource(SharedRes.strings.electricity_simulation_speed)
    val speeds = SimulationSpeed.entries
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tourTarget(LocalEditorTour.current, TourStep.SPEED)
            .semantics { contentDescription = label }
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
    ) {
        speeds.forEachIndexed { index, option ->
            AppSegment(
                checked = option == speed,
                onClick = { onAction(ElectricityEditorAction.SetSpeed(option)) },
                position = segmentPosition(index, speeds.size),
                modifier = Modifier.weight(1f),
            ) {
                Text(text = speedLabel(option), maxLines = 1)
            }
        }
    }
}

/** The rain label and switch at the end of the controls row; the pair toggles it. */
@Composable
private fun RainToggle(raining: Boolean, onAction: (ElectricityEditorAction) -> Unit) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = raining,
                role = Role.Switch,
                onValueChange = { onAction(ElectricityEditorAction.SetRain(it)) },
            )
            .padding(start = spacing.small)
            // The row was full width before; the pair still gets a 48 dp target.
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Text(
            text = stringResource(SharedRes.strings.electricity_simulation_rain),
            style = MaterialTheme.typography.bodyLarge,
        )
        Switch(checked = raining, onCheckedChange = null)
    }
}

/** The store's label, else its catalog name. */
@Composable
internal fun partName(
    elementId: String,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
): String {
    val element = plan.elements.firstOrNull { it.id == elementId }
    return element?.settings?.label
        ?: element?.let { catalog[it.shortName]?.name }
        ?: stringResource(SharedRes.strings.electricity_unknown_element)
}

/** "Large Battery runs flat at 03:10", or "… lasts the day, lowest 12 % at 06:00". */
@Composable
private fun verdictText(
    verdict: ForecastVerdict,
    hour: Double,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    storage: StorageCatalog,
): String {
    val name = partName(verdict.elementId, plan, catalog)
    val time = formatClock(hour)
    return when (verdict) {
        is ForecastVerdict.RunsOut -> stringResource(
            when (verdict.kind) {
                StoreKind.WATER -> SharedRes.strings.electricity_verdict_runs_dry
                StoreKind.CONTAINER -> SharedRes.strings.electricity_verdict_container_empty
                StoreKind.BATTERY -> SharedRes.strings.electricity_verdict_runs_flat
            },
            name,
            time,
        )
        is ForecastVerdict.Lasts -> stringResource(
            SharedRes.strings.electricity_verdict_lasts,
            name,
            time,
            verdict.minPercent,
        )
        is ForecastVerdict.Fills ->
            stringResource(SharedRes.strings.electricity_verdict_container_full, name, time)
        is ForecastVerdict.GoesOut -> stringResource(
            if (verdict.full) {
                SharedRes.strings.electricity_verdict_goes_out_full
            } else {
                SharedRes.strings.electricity_verdict_out_of_wood
            },
            name,
            time,
        )
        is ForecastVerdict.LimitReached -> {
            val filter = plan.elements.firstOrNull { it.id == verdict.conveyorId }
                ?.settings?.conveyor?.filters?.getOrNull(verdict.filterIndex)
            val what = filter?.let { filterName(it, storage) }.orEmpty()
            stringResource(SharedRes.strings.electricity_verdict_limit, name, what, time)
        }
    }
}

/** "06:10 · Large Battery · is empty"; the weather has no part. */
@Composable
internal fun logLine(
    entry: SimulationLogEntry,
    plan: ElectricityPlan,
    catalog: ImmutableMap<String, ElectricityComponent>,
    storage: StorageCatalog = StorageCatalog.Empty,
): String {
    val event = entry.event
    val name = event.elementId?.let { partName(it, plan, catalog) }
    // A conveyor run: "12:01 · Conveyor · moved 256 × Metal Ore, 128 × Sulfur Ore".
    val moved = entry.moved.joinToString(", ") {
        "${it.amount} × ${storage.items[it.item]?.name ?: it.item}"
    }
    val what = listOf(stringResource(eventText(event)), moved).filter { it.isNotEmpty() }
        .joinToString(" ")
    return listOfNotNull(formatClock(entry.hourOfDay), name, what).joinToString(" · ")
}

private val ChartHeight = 120.dp
