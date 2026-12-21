package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.pluralStringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_delete
import pl.cuyer.rusthub.electricity_duplicate
import pl.cuyer.rusthub.electricity_element_count
import pl.cuyer.rusthub.electricity_fit_to_view
import pl.cuyer.rusthub.electricity_show_tour
import pl.cuyer.rusthub.electricity_redo
import pl.cuyer.rusthub.electricity_rename
import pl.cuyer.rusthub.electricity_simulate
import pl.cuyer.rusthub.electricity_simulation_end
import pl.cuyer.rusthub.electricity_simulation_paused
import pl.cuyer.rusthub.electricity_simulation_running
import pl.cuyer.rusthub.electricity_undo
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.other_options
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.LocalEditorTour
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.TourStep
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.tourTarget
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.electricity_clear_board

/**
 * Back, the plan's name and size, undo, redo, ▶ and the plan menu (spec §4). While [simulating]:
 * ✕ ends it, the subtitle says whether it runs or is [paused], and nothing else is offered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorTopBar(
    name: String,
    elementCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    simulating: Boolean,
    paused: Boolean,
    onAction: (ElectricityEditorAction) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onShowGuide: () -> Unit,
) {
    TopAppBar(
        colors = appTopAppBarColors(),
        title = {
            Column {
                Text(text = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = when {
                        !simulating -> pluralStringResource(
                            SharedRes.plurals.electricity_element_count,
                            elementCount,
                            elementCount,
                        )
                        paused -> stringResource(
                            SharedRes.strings.electricity_simulation_paused,
                        )
                        else -> stringResource(SharedRes.strings.electricity_simulation_running)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        navigationIcon = {
            if (simulating) {
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.EndSimulation) },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag(TestTags.ELECTRICITY_END_SIMULATION),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(
                            SharedRes.strings.electricity_simulation_end,
                        ),
                    )
                }
            } else {
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.NavigateUp) },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(SharedRes.strings.navigate_up),
                    )
                }
            }
        },
        actions = {
            // Simulation mode offers no edits, so neither undo, redo, ▶ nor the menu.
            if (!simulating) {
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.Undo) },
                    enabled = canUndo,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag(TestTags.ELECTRICITY_UNDO),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = stringResource(SharedRes.strings.electricity_undo),
                    )
                }
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.Redo) },
                    enabled = canRedo,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag(TestTags.ELECTRICITY_REDO),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = stringResource(SharedRes.strings.electricity_redo),
                    )
                }
                IconButton(
                    onClick = { onAction(ElectricityEditorAction.StartSimulation) },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier
                        .tourTarget(LocalEditorTour.current, TourStep.SIMULATE)
                        .testTag(TestTags.ELECTRICITY_SIMULATE),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(SharedRes.strings.electricity_simulate),
                    )
                }
                PlanMenu(
                    canClear = elementCount > 0,
                    onAction = onAction,
                    onRename = onRename,
                    onDelete = onDelete,
                    onShowGuide = onShowGuide,
                )
            }
        },
    )
}

@Composable
private fun PlanMenu(
    canClear: Boolean,
    onAction: (ElectricityEditorAction) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onShowGuide: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { open = true },
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.testTag(TestTags.ELECTRICITY_MORE),
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(SharedRes.strings.other_options),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(text = stringResource(SharedRes.strings.electricity_rename)) },
                onClick = {
                    open = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(SharedRes.strings.electricity_duplicate)) },
                onClick = {
                    open = false
                    onAction(ElectricityEditorAction.Duplicate)
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(SharedRes.strings.electricity_fit_to_view)) },
                onClick = {
                    open = false
                    onAction(ElectricityEditorAction.FitToView)
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(SharedRes.strings.electricity_clear_board)) },
                enabled = canClear,
                onClick = {
                    open = false
                    onAction(ElectricityEditorAction.Clear)
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(SharedRes.strings.electricity_show_tour)) },
                onClick = {
                    open = false
                    onShowGuide()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(SharedRes.strings.electricity_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}

/**
 * The one-line message and the summary strip; the palette and Wire buttons float over the
 * board (EditorFabs), and ▶ sits in the top bar.
 */
@Composable
internal fun EditorBottomBar(
    message: String?,
    strip: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.navigationBars.only(
                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                ),
            ),
    ) {
        AnimatedVisibility(visible = message != null) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.medium, vertical = spacing.xsmall)
                    .testTag(TestTags.ELECTRICITY_MESSAGE)
                    // Rejections and wire-mode hints are read out as they appear.
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        strip()
    }
}
