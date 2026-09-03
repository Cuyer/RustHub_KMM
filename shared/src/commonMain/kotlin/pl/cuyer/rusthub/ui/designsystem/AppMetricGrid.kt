package pl.cuyer.rusthub.ui.designsystem

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.presentation.model.DetailUi

/**
 * Shared sizing for the metric grid so the lazy and non-lazy renderings of the same data cannot
 * drift apart. [AppMetricGrid] lays cells out itself; screens whose whole page is nothing but
 * metrics use [adaptiveCells] with a `LazyVerticalGrid` instead, which virtualizes.
 */
object AppMetricGridDefaults {
    val MinCellWidth: Dp = 148.dp
    val Gap: Dp = 8.dp
    const val MaxColumns: Int = 3

    /**
     * `GridCells.Adaptive` with the same 1..[MaxColumns] clamp [AppMetricGrid] applies. The stock
     * adaptive rule keeps widening on tablets, which would give the lazy grid a different column
     * count than the inline one for the same data.
     */
    fun adaptiveCells(
        minSize: Dp = MinCellWidth,
        maxColumns: Int = MaxColumns,
    ): GridCells = CappedAdaptiveCells(minSize, maxColumns)

    /**
     * The column count [AppMetricGrid] would choose for [availableWidth], as a plain function.
     *
     * Exposed so a page that already measures itself once can hand the answer to
     * `AppMetricGrid(columnCount = ...)` rather than paying for a `BoxWithConstraints` per grid.
     * Server details is the case that needs it: three grids sit in one full-width scroll column
     * behind the same insets, so measuring three times re-runs content composition on every
     * constraint change for a width that cannot differ between them.
     */
    fun columnCount(
        availableWidth: Dp,
        minCellWidth: Dp = MinCellWidth,
        maxColumns: Int = MaxColumns,
    ): Int = ((availableWidth + Gap) / (minCellWidth + Gap))
        .toInt()
        .coerceIn(1, maxColumns)
}

@Stable
private data class CappedAdaptiveCells(
    private val minSize: Dp,
    private val maxColumns: Int,
) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(
        availableSize: Int,
        spacing: Int,
    ): List<Int> {
        val count = ((availableSize + spacing) / (minSize.roundToPx() + spacing))
            .coerceIn(1, maxColumns)
        val gridSize = availableSize - spacing * (count - 1)
        val cellSize = gridSize / count
        val remainder = gridSize % count
        return List(count) { index -> cellSize + if (index < remainder) 1 else 0 }
    }
}

/**
 * Compact, adaptive facts grid used by data-heavy detail screens.
 *
 * Labels deliberately sit above values so longer translations cannot collide with the next cell.
 * The low, sharp tonal surfaces keep dense Rust data readable without turning every fact into an
 * elevated card.
 *
 * [columnCount] is for callers that already measured the pane; leaving it null keeps the original
 * self-measuring behaviour.
 */
@Composable
fun AppMetricGrid(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = AppMetricGridDefaults.MinCellWidth,
    columnCount: Int? = null,
    equalRowHeights: Boolean = false,
) {
    AppMetricGrid(
        items = details,
        modifier = modifier,
        minCellWidth = minCellWidth,
        columnCount = columnCount,
        equalRowHeights = equalRowHeights,
    ) { detail, cellModifier ->
        AppMetricCell(
            label = detail.title,
            value = detail.value,
            modifier = cellModifier,
        )
    }
}

/**
 * The same grid for facts that are not [DetailUi].
 *
 * Server details carries a tone colour and a country flag per fact, which do not fit a
 * `title`/`value` pair, so rather than flattening that model into one - or hand-rolling a second
 * chunking layout that would drift from this one - the caller renders its own cell and inherits
 * the adaptive column count, the gap and the filler-cell handling from here.
 *
 * [cell] receives the `Modifier` carrying the cell's `weight`; it has to be applied or the row
 * collapses to its children's intrinsic widths.
 */
@Composable
fun <T> AppMetricGrid(
    items: ImmutableList<T>,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = AppMetricGridDefaults.MinCellWidth,
    columnCount: Int? = null,
    equalRowHeights: Boolean = false,
    cell: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    if (items.isEmpty()) return

    if (columnCount != null) {
        AppMetricRows(
            items = items,
            columnCount = columnCount,
            modifier = modifier.fillMaxWidth(),
            equalRowHeights = equalRowHeights,
            cell = cell,
        )
    } else {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            AppMetricRows(
                items = items,
                columnCount = AppMetricGridDefaults.columnCount(maxWidth, minCellWidth),
                modifier = Modifier,
                equalRowHeights = equalRowHeights,
                cell = cell,
            )
        }
    }
}

/**
 * Chunks [items] into equal-weight rows, padding the last row with invisible filler cells so a
 * trailing cell keeps its column's width instead of stretching across the leftovers.
 *
 * [equalRowHeights] measures a row at its tallest cell's intrinsic height and stretches the rest
 * to match. Off by default because it costs a second measure pass and buys nothing for a grid of
 * short figures; on for grids whose values wrap, where three tinted tiles of three different
 * heights read as a broken row rather than a set.
 */
@Composable
private fun <T> AppMetricRows(
    items: ImmutableList<T>,
    columnCount: Int,
    modifier: Modifier,
    equalRowHeights: Boolean,
    cell: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val gap = AppMetricGridDefaults.Gap
    val rows = remember(items, columnCount) { items.chunked(columnCount) }
    val rowModifier = if (equalRowHeights) {
        Modifier.fillMaxWidth().height(IntrinsicSize.Min)
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        rows.forEach { rowItems ->
            Row(
                modifier = rowModifier,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                rowItems.forEach { item ->
                    val cellModifier = if (equalRowHeights) {
                        Modifier.weight(1f).fillMaxHeight()
                    } else {
                        Modifier.weight(1f)
                    }
                    cell(item, cellModifier)
                }
                repeat(columnCount - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * One tile of [AppMetricGrid].
 *
 * [valueColor] and [leadingContent] exist for facts that carry more than a number: a server's
 * status is coloured by whether it is up, and its country is a flag beside the name. All three
 * extras default to the plain two-line tile, so a caller that uses none renders exactly what it
 * did before.
 *
 * [valueMaxLines] is for grids that hold the occasional sentence rather than a figure - server
 * details prints "Sep 3, 2026, 4:05 AM (1 hour ago)" beside its numbers, which needs the third
 * line the numeric grids would only ever waste.
 */
@Composable
fun AppMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueMaxLines: Int = 2,
    leadingContent: (@Composable () -> Unit)? = null,
) {
    Surface(
        // Label and value are two Text nodes, so an unmerged cell is two TalkBack
        // stops with nothing tying the number to the stat it belongs to.
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (leadingContent == null) {
                AppMetricValue(value = value, color = valueColor, maxLines = valueMaxLines)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AppMetricGridDefaults.Gap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    leadingContent()
                    AppMetricValue(
                        value = value,
                        color = valueColor,
                        maxLines = valueMaxLines,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * The figure of the tile: one scale up, tabular, so "2/150" reads as a number and a row of tiles
 * lines up.
 */
@Composable
private fun AppMetricValue(
    value: String,
    color: Color,
    maxLines: Int,
    modifier: Modifier = Modifier,
) {
    AppFigure(
        text = value,
        modifier = modifier,
        style = MaterialTheme.typography.titleLargeEmphasized,
        color = color,
        maxLines = maxLines,
    )
}
