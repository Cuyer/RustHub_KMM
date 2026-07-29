package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.android.theme.spacing

private const val SKELETON_ROW_COUNT = 8

@Composable
fun ItemDetailsShimmer(modifier: Modifier = Modifier) {
    // A plain Column with a bounded height measures every row after the
    // available space runs out with a zero-height constraint, so the tail rows
    // collapse onto one another and their content draws across neighbours.
    // LazyColumn only composes the rows that actually fit, so the skeleton can
    // never overflow itself no matter how short the pane is.
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics {},
        contentPadding = PaddingValues(
            horizontal = spacing.xmedium,
            vertical = spacing.medium,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        userScrollEnabled = false,
    ) {
        item(key = "chips", contentType = "chips") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(32.dp)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                    )
                }
            }
        }
        items(
            count = SKELETON_ROW_COUNT,
            key = { index -> "row-$index" },
            contentType = { "row" },
        ) {
            ItemListItemShimmer(modifier = Modifier.fillMaxWidth())
        }
    }
}
