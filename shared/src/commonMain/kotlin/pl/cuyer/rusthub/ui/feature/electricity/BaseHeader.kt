package pl.cuyer.rusthub.ui.feature.electricity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.base_segment_electricity
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.farming
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.testing.TestTags

/**
 * Base's Electricity | Farming switch (spec §5, nav-entry variant B). Both segments show it
 * as their first row, at the same width, so it stays put while the segment under it changes.
 * Farming's label is the bar's own "Farming" string, so the two never drift apart.
 */
@Composable
fun BaseHeader(
    selected: BaseSegment,
    onSelect: (BaseSegment) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
    ) {
        AppSegment(
            checked = selected == BaseSegment.ELECTRICITY,
            onClick = { onSelect(BaseSegment.ELECTRICITY) },
            position = SegmentPosition.LEADING,
            modifier = Modifier
                .weight(1f)
                .testTag(TestTags.BASE_SEGMENT_ELECTRICITY),
        ) {
            Text(
                text = stringResource(SharedRes.strings.base_segment_electricity),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppSegment(
            checked = selected == BaseSegment.FARMING,
            onClick = { onSelect(BaseSegment.FARMING) },
            position = SegmentPosition.TRAILING,
            modifier = Modifier
                .weight(1f)
                .testTag(TestTags.BASE_SEGMENT_FARMING),
        ) {
            Text(
                text = stringResource(SharedRes.strings.farming),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
