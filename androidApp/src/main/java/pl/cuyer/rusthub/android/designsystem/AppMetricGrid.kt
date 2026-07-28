package pl.cuyer.rusthub.android.designsystem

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.presentation.model.DetailUi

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
    minCellWidth: Dp = 148.dp,
) {
    if (details.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gap = 8.dp
        val columnCount = ((maxWidth + gap) / (minCellWidth + gap))
            .toInt()
            .coerceIn(1, 3)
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
        modifier = modifier,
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
            Text(
                text = value,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
