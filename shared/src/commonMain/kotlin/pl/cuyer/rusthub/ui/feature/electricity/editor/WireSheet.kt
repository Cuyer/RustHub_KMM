package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireColor
import pl.cuyer.rusthub.electricity_colour_blue
import pl.cuyer.rusthub.electricity_colour_gray
import pl.cuyer.rusthub.electricity_colour_green
import pl.cuyer.rusthub.electricity_colour_light_blue
import pl.cuyer.rusthub.electricity_colour_orange
import pl.cuyer.rusthub.electricity_colour_pink
import pl.cuyer.rusthub.electricity_colour_purple
import pl.cuyer.rusthub.electricity_colour_red
import pl.cuyer.rusthub.electricity_colour_white
import pl.cuyer.rusthub.electricity_colour_yellow
import pl.cuyer.rusthub.electricity_wire_colour
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.ui.theme.spacing
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import pl.cuyer.rusthub.electricity_pipe_carries
import pl.cuyer.rusthub.electricity_pipe_nothing
import pl.cuyer.rusthub.electricity_pipe_change
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection

/**
 * A tapped wire: what joins what and what it carries, with Delete beside them, then its
 * colour (power wires only: pipes have none, spec §2). Default and gray are one colour, as in
 * the game's wire tool.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WireSheet(
    wire: Wire,
    title: String,
    pill: WirePill?,
    onAction: (ElectricityEditorAction) -> Unit,
    modifier: Modifier = Modifier,
    /** For a pipe: what its conveyor moves, and the conveyor; both null without one. */
    carries: String? = null,
    conveyorId: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.medium)
            .padding(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (pill != null) {
                    Text(
                        text = pill.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (pill.state == PillState.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            DeleteIconButton(onClick = { onAction(ElectricityEditorAction.DeleteWire(wire.id)) })
        }
        if (wire.kind == IoKind.INDUSTRIAL) {
            PipeChip(
                carries = carries,
                onChange = conveyorId?.let { id ->
                    { onAction(ElectricityEditorAction.Select(EditorSelection.Element(id))) }
                },
            )
        }
        if (wire.kind == IoKind.ELECTRIC) {
            Text(
                text = stringResource(SharedRes.strings.electricity_wire_colour),
                style = MaterialTheme.typography.labelLarge,
            )
            FlowRow(modifier = Modifier.selectableGroup()) {
                val current = wire.color ?: WireColor.GRAY
                WireColor.entries.forEach { colour ->
                    ColourSwatch(
                        colour = colour,
                        selected = colour == current,
                        onClick = {
                            val stored = colour.takeUnless { it == WireColor.GRAY }
                            onAction(ElectricityEditorAction.SetWireColor(wire.id, stored))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColourSwatch(colour: WireColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(colour.label())
    Box(
        modifier = Modifier
            .size(SwatchTouch)
            .clip(CircleShape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(SwatchSize)
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        // A white swatch on the light sheet has nothing but this ring.
                        MaterialTheme.colorScheme.outline
                    },
                    shape = CircleShape,
                )
                .padding(if (selected) 5.dp else 2.dp)
                .background(BoardPalette.wire(colour), CircleShape),
        )
    }
}

private fun WireColor.label(): StringResource = when (this) {
    WireColor.GRAY -> SharedRes.strings.electricity_colour_gray
    WireColor.RED -> SharedRes.strings.electricity_colour_red
    WireColor.GREEN -> SharedRes.strings.electricity_colour_green
    WireColor.BLUE -> SharedRes.strings.electricity_colour_blue
    WireColor.YELLOW -> SharedRes.strings.electricity_colour_yellow
    WireColor.PINK -> SharedRes.strings.electricity_colour_pink
    WireColor.PURPLE -> SharedRes.strings.electricity_colour_purple
    WireColor.ORANGE -> SharedRes.strings.electricity_colour_orange
    WireColor.WHITE -> SharedRes.strings.electricity_colour_white
    WireColor.LIGHT_BLUE -> SharedRes.strings.electricity_colour_light_blue
}

private val SwatchTouch = 48.dp
private val SwatchSize = 34.dp

/** What a pipe carries, and "Change" to open its conveyor (doc §10.13). */
@Composable
private fun PipeChip(carries: String?, onChange: (() -> Unit)?) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = spacing.medium, vertical = spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (carries != null && onChange != null) {
                    stringResource(SharedRes.strings.electricity_pipe_carries, carries)
                } else {
                    stringResource(SharedRes.strings.electricity_pipe_nothing)
                },
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (onChange != null) {
                TextButton(onClick = onChange) {
                    Text(text = stringResource(SharedRes.strings.electricity_pipe_change))
                }
            }
        }
    }
}
