package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.pluralStringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.electricity_problems_count
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.LocalEditorTour
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.TourStep
import pl.cuyer.rusthub.ui.feature.electricity.editor.tour.tourTarget
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * Under the board: the start time (tap to change it), power and water balance, battery level,
 * and the problem count (tap for the list, hidden at zero). The values wait for the first
 * readings rather than flash zeros.
 */
@Composable
internal fun SummaryStrip(
    startHour: Double,
    totals: PlanTotals?,
    problemCount: Int,
    onClockClick: () -> Unit,
    onProblemsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .tourTarget(LocalEditorTour.current, TourStep.SUMMARY)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (hours, _) = clockParts(startHour)
        StripChip(
            text = formatClock(startHour),
            icon = if (hours in DAY_HOURS) Icons.Filled.WbSunny else Icons.Filled.NightsStay,
            onClick = onClockClick,
            modifier = Modifier.testTag(TestTags.ELECTRICITY_CLOCK),
        )
        if (totals != null) {
            StripChip(text = formatPower(totals))
            formatWater(totals)?.let { StripChip(text = it) }
            formatBattery(totals)?.let { StripChip(text = it) }
        }
        if (problemCount > 0) {
            StripChip(
                text = pluralStringResource(
                    SharedRes.plurals.electricity_problems_count,
                    problemCount,
                    problemCount,
                ),
                icon = Icons.Filled.Warning,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                onClick = onProblemsClick,
                // A change in the count is read out without moving focus.
                modifier = Modifier
                    .testTag(TestTags.ELECTRICITY_PROBLEMS)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun StripChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(horizontal = spacing.xmedium, vertical = spacing.small),
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
    if (onClick == null) {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.minimumInteractiveComponentSize(),
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    }
}

/** When the clock shows the sun rather than the moon; the strip's icon only. */
private val DAY_HOURS = 6..19
