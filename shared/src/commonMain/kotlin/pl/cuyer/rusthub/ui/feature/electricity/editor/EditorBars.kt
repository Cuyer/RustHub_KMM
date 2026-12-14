package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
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
import pl.cuyer.rusthub.electricity_add_element
import pl.cuyer.rusthub.electricity_delete
import pl.cuyer.rusthub.electricity_duplicate
import pl.cuyer.rusthub.electricity_element_count
import pl.cuyer.rusthub.electricity_fit_to_view
import pl.cuyer.rusthub.electricity_redo
import pl.cuyer.rusthub.electricity_rename
import pl.cuyer.rusthub.electricity_undo
import pl.cuyer.rusthub.electricity_wire
import pl.cuyer.rusthub.navigate_up
import pl.cuyer.rusthub.other_options
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.ui.designsystem.AppOutlinedButton
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.appTopAppBarColors
import pl.cuyer.rusthub.ui.theme.spacing

/** Back, the plan's name and size, undo, redo, and the plan menu (spec §4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditorTopBar(
    name: String,
    elementCount: Int,
    canUndo: Boolean,
    canRedo: Boolean,
    onAction: (ElectricityEditorAction) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    TopAppBar(
        colors = appTopAppBarColors(),
        title = {
            Column {
                Text(text = name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = pluralStringResource(
                        SharedRes.plurals.electricity_element_count,
                        elementCount,
                        elementCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        navigationIcon = {
            IconButton(
                onClick = { onAction(ElectricityEditorAction.NavigateUp) },
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.navigate_up),
                )
            }
        },
        actions = {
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
            PlanMenu(onAction = onAction, onRename = onRename, onDelete = onDelete)
        },
    )
}

@Composable
private fun PlanMenu(
    onAction: (ElectricityEditorAction) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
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
 * The one-line message, the summary strip, then "+ Element" and the Wire toggle. There is no
 * Simulate button until simulation mode exists (plan Ruling 15).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EditorBottomBar(
    message: String?,
    wireMode: Boolean,
    strip: @Composable () -> Unit,
    onAddElement: () -> Unit,
    onAction: (ElectricityEditorAction) -> Unit,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.medium)
                .padding(top = spacing.xsmall, bottom = spacing.xmedium),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            AppOutlinedButton(
                onClick = onAddElement,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TestTags.ELECTRICITY_ADD_ELEMENT),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_add_element))
            }
            ToggleButton(
                checked = wireMode,
                onCheckedChange = { onAction(ElectricityEditorAction.ToggleWireMode) },
                modifier = Modifier
                    .weight(1f)
                    .testTag(TestTags.ELECTRICITY_WIRE_MODE),
            ) {
                Text(text = stringResource(SharedRes.strings.electricity_wire))
            }
        }
    }
}
