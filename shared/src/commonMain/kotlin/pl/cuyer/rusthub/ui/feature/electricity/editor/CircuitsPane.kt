package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.pluralStringResource
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.back
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.electricity_circuit_insert
import pl.cuyer.rusthub.electricity_circuit_insert_note
import pl.cuyer.rusthub.electricity_circuit_not_in_catalog
import pl.cuyer.rusthub.electricity_circuit_parts
import pl.cuyer.rusthub.electricity_circuit_parts_missing
import pl.cuyer.rusthub.electricity_circuit_parts_title
import pl.cuyer.rusthub.electricity_circuit_what_it_does
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitCard
import pl.cuyer.rusthub.presentation.features.electricity.circuits.CircuitInsert
import pl.cuyer.rusthub.presentation.features.electricity.circuits.ElectricityCircuit
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorStatus
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.presentation.features.electricity.editor.PaletteEntry
import pl.cuyer.rusthub.ui.designsystem.AppAsyncImage
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * One ready-made circuit on the Circuits tab (doc §10.12): up to four of its parts' icons,
 * its name, what it does in one line and how many parts it has, with the missing ones.
 */
@Composable
internal fun CircuitCardItem(card: CircuitCard, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(spacing.xmedium),
        verticalArrangement = Arrangement.spacedBy(spacing.small),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
            card.icons.forEach { CircuitPartIcon(it) }
        }
        Text(text = card.name, style = MaterialTheme.typography.titleSmall)
        Text(
            text = card.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val parts = pluralStringResource(
            SharedRes.plurals.electricity_circuit_parts,
            card.partCount,
            card.partCount,
        )
        val missing = if (card.missingCount > 0) {
            pluralStringResource(
                SharedRes.plurals.electricity_circuit_parts_missing,
                card.missingCount,
                card.missingCount,
            )
        } else {
            null
        }
        Text(
            text = listOfNotNull(parts, missing).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium,
            color = if (missing != null) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * A circuit before it is inserted: its drawing, what it does, its parts and the Insert button.
 * It replaces the palette's content until Back. [listModifier] sizes its scrolling list: the
 * panel's height beside the board, a capped height in the sheet.
 */
@Composable
internal fun CircuitPreview(
    circuit: ElectricityCircuit,
    catalog: ImmutableMap<String, ElectricityComponent>,
    rules: ElectricityRules,
    palette: ImmutableList<PaletteEntry>,
    onBack: () -> Unit,
    onInsert: () -> Unit,
    listModifier: Modifier,
) {
    val plan = remember(circuit, catalog, rules) {
        CircuitInsert.insert(PreviewPlan, circuit, catalog, rules).plan
    }
    val board = remember(plan, catalog) {
        ElectricityEditorState(status = EditorStatus.READY, plan = plan, catalog = catalog)
    }
    // Distinct parts in the circuit's order, with how many of each.
    val parts = remember(circuit) {
        circuit.parts.groupingBy { it.shortName }.eachCount().toList()
    }
    val insertable = parts.any { (shortName, _) -> shortName in catalog }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(SharedRes.strings.back),
                )
            }
            Text(
                text = stringResource(circuit.name),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        }
        LazyColumn(
            modifier = listModifier,
            contentPadding = PaddingValues(
                start = spacing.medium,
                end = spacing.medium,
                bottom = spacing.medium,
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            item(key = "drawing") { CircuitDrawing(plan, board) }
            item(key = "what") {
                Column(
                    modifier = Modifier.padding(top = spacing.small),
                    verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
                ) {
                    Text(
                        text = stringResource(SharedRes.strings.electricity_circuit_what_it_does),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(circuit.description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item(key = "parts_title") {
                Text(
                    text = stringResource(SharedRes.strings.electricity_circuit_parts_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier
                        .padding(top = spacing.small)
                        .semantics { heading() },
                )
            }
            items(parts, key = { (shortName, _) -> "part_$shortName" }) { (shortName, count) ->
                CircuitPartRow(
                    shortName = shortName,
                    entry = palette.firstOrNull { it.shortName == shortName },
                    count = count,
                )
            }
            item(key = "insert") {
                Column(
                    modifier = Modifier.padding(top = spacing.small),
                    verticalArrangement = Arrangement.spacedBy(spacing.small),
                ) {
                    AppFilledButton(
                        onClick = onInsert,
                        enabled = insertable,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(SharedRes.strings.electricity_circuit_insert))
                    }
                    Text(
                        text = stringResource(SharedRes.strings.electricity_circuit_insert_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The circuit drawn with the board's own drawing, fitted, and with no gestures. */
@Composable
private fun CircuitDrawing(plan: ElectricityPlan, board: ElectricityEditorState) {
    val density = LocalDensity.current
    // In dp, as the board's transform counts.
    var size by remember { mutableStateOf(Size.Zero) }
    BoardCanvas(
        state = board,
        transform = { circuitPreviewTransform(plan, size) },
        overlay = { BoardOverlay.None },
        modifier = Modifier
            .fillMaxWidth()
            .height(PreviewHeight)
            .clip(MaterialTheme.shapes.large)
            .onSizeChanged {
                size = with(density) { Size(it.width.toDp().value, it.height.toDp().value) }
            },
    )
}

@Composable
private fun CircuitPartRow(shortName: String, entry: PaletteEntry?, count: Int) {
    // A part the catalog lacks is greyed: Insert leaves it out. The line saying so is not.
    val greyed = Modifier.alpha(if (entry == null) MissingAlpha else 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
    ) {
        Box(modifier = greyed) {
            if (entry != null) PaletteIcon(entry) else CircuitPartIcon(null)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry?.name ?: shortName,
                modifier = greyed,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry == null) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_circuit_not_in_catalog),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = "×$count",
            modifier = greyed,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** A part's icon in the palette tile's frame, without the power pill. */
@Composable
private fun CircuitPartIcon(iconUrl: String?) {
    Box(
        modifier = Modifier
            .size(TileIconBox)
            .background(
                MaterialTheme.colorScheme.surfaceContainerHighest,
                MaterialTheme.shapes.medium,
            )
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center,
    ) {
        AppAsyncImage(
            imageUrl = iconUrl,
            contentDescription = null,
            modifier = Modifier.size(TileIcon),
        )
    }
}

/** The empty plan a preview builds its circuit into. */
private val PreviewPlan =
    ElectricityPlan(id = "preview", name = "", createdAtMs = 0, updatedAtMs = 0)

/** The preview's height, in dp. */
const val CIRCUIT_PREVIEW_HEIGHT = 280f

/**
 * How a preview fits its circuit into a [viewport] in dp: whole, below the board's smallest
 * scale when the circuit is too tall for it, since nobody zooms a preview.
 */
fun circuitPreviewTransform(plan: ElectricityPlan, viewport: Size): BoardTransform =
    fitTransform(plan, viewport, padding = PreviewPadding, minScale = PreviewMinScale)

private val PreviewHeight = CIRCUIT_PREVIEW_HEIGHT.dp
private const val PreviewPadding = 8f
private const val PreviewMinScale = 0.05f
private const val MissingAlpha = 0.5f
