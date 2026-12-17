package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.dismiss
import pl.cuyer.rusthub.electricity_add_element
import pl.cuyer.rusthub.electricity_wire
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.LocalEditorTour
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.TourStep
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.tourTarget
import pl.cuyer.rusthub.ui.testing.TestTags
import kotlin.math.roundToInt

/**
 * How far the floating buttons rise above the board's bottom so they ride on the phone
 * sheet's top edge: the part of the board the sheet covers. [sheetTop] is the sheet's top
 * in the same units as [containerHeight], or null when no sheet is up.
 */
internal fun fabLift(containerHeight: Float, sheetTop: Float?): Float {
    if (sheetTop == null) return 0f
    return (containerHeight - sheetTop).coerceIn(0f, containerHeight)
}

/**
 * The board's floating buttons in its bottom end corner, lifted by [fabLift] above a sheet
 * whose top [sheetTop] gives in px (read while placing, so a dragged sheet carries them
 * without recomposing). They never rise past the board's top.
 */
@Composable
internal fun EditorFabsLayer(
    sheetTop: () -> Float?,
    margin: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val fabs = measurables.map { it.measure(loose) }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        layout(width, height) {
            val gap = margin.roundToPx()
            val lift = fabLift(height.toFloat(), sheetTop()).roundToInt()
            fabs.forEach { fab ->
                val y = (height - lift - gap - fab.height).coerceAtLeast(gap)
                fab.place(width - fab.width - gap, y)
            }
        }
    }
}

/**
 * A small Wire-mode toggle above a "+" that opens the palette and turns into an "X" that
 * closes it while it is open.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EditorFabs(
    paletteOpen: Boolean,
    wireMode: Boolean,
    onPalette: () -> Unit,
    onWire: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tour = LocalEditorTour.current
    val wireLabel = stringResource(SharedRes.strings.electricity_wire)
    val paletteLabel = if (paletteOpen) {
        stringResource(SharedRes.strings.dismiss)
    } else {
        stringResource(SharedRes.strings.electricity_add_element)
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SmallFloatingActionButton(
            onClick = onWire,
            containerColor = if (wireMode) colors.primary else colors.secondaryContainer,
            contentColor = if (wireMode) colors.onPrimary else colors.onSecondaryContainer,
            modifier = Modifier
                .tourTarget(tour, TourStep.WIRE)
                .testTag(TestTags.ELECTRICITY_WIRE_MODE)
                .semantics { selected = wireMode },
        ) {
            Icon(imageVector = Icons.Filled.Cable, contentDescription = wireLabel)
        }
        ToggleFloatingActionButton(
            checked = paletteOpen,
            onCheckedChange = { onPalette() },
            modifier = Modifier
                .tourTarget(tour, TourStep.ADD)
                .testTag(TestTags.ELECTRICITY_ADD_ELEMENT)
                .semantics { contentDescription = paletteLabel },
        ) {
            val progress = checkedProgress
            val icon = if (progress > 0.5f) Icons.Filled.Close else Icons.Filled.Add
            Icon(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.animateIcon({ progress }),
            )
        }
    }
}
