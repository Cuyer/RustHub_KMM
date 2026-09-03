@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared rhythm for the item screens' label/value pairs.
 *
 * Two gaps, deliberately a factor of four apart: [LabelGap] inside one pair and
 * [PairGap] between neighbouring pairs. A single small gap everywhere — which is
 * what the loot rows used to do with 6 dp — makes "Chance 4.0%  Amount x1" read
 * as four loose words, because the eye gets no cue for where one fact ends and
 * the next begins. Grouping is carried by proximity here, not by a font-weight
 * step, which is the only separator these rows used to have.
 */
object ItemLabelValueDefaults {
    /** Gap between a label and the figure that belongs to it. */
    val LabelGap: Dp = 4.dp

    /** Gap between two adjacent label/value pairs sitting on the same line. */
    val PairGap: Dp = 16.dp
}

/**
 * An inline "label then number" pair, e.g. `Chance 4.0%`.
 *
 * The value goes through [AppFigure] so it carries tabular digits: stacked rows
 * of these line their numbers up instead of shuffling by a digit's width, and
 * the value stays legible when it changes under an animation.
 *
 * Semantics are merged so a screen reader announces "Chance 4.0%" as one stop
 * rather than reading the label and the number as two unrelated nodes.
 */
@Composable
fun ItemLabelValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
    valueStyle: TextStyle = MaterialTheme.typography.labelLargeEmphasized,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(ItemLabelValueDefaults.LabelGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AppFigure(
            text = value,
            style = valueStyle,
            color = valueColor,
        )
    }
}

/**
 * Full-width variant: the label holds the start, the figure hugs the end.
 *
 * Used for the stacked rows inside an expanded card, where several of these sit
 * one above another. The label takes the flexible width so a long translation
 * truncates instead of shoving the number off its column, and the tabular value
 * from [AppFigure] keeps that column straight down the card.
 */
@Composable
fun ItemLabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    valueStyle: TextStyle = MaterialTheme.typography.titleMediumEmphasized,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(ItemLabelValueDefaults.PairGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            style = labelStyle,
            color = labelColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        AppFigure(
            text = value,
            style = valueStyle,
            color = valueColor,
            textAlign = TextAlign.End,
        )
    }
}
