package pl.cuyer.rusthub.ui.designsystem

import pl.cuyer.rusthub.ui.designsystem.AppFigure
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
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
 */
@Composable
fun AppMetricGrid(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = AppMetricGridDefaults.MinCellWidth,
) {
    if (details.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gap = AppMetricGridDefaults.Gap
        val columnCount = ((maxWidth + gap) / (minCellWidth + gap))
            .toInt()
            .coerceIn(1, AppMetricGridDefaults.MaxColumns)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            details.chunked(columnCount).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    rowItems.forEach { detail ->
                        AppMetricCell(
                            label = detail.title,
                            value = detail.value,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columnCount - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun AppMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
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
            // The value is the figure of the tile: one scale up, tabular, so
            // "2/150" reads as a number and a row of tiles lines up.
            AppFigure(
                text = value,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
            )
        }
    }
}
