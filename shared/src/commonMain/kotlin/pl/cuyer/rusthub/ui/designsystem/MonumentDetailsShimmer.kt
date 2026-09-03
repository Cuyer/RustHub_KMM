package pl.cuyer.rusthub.ui.designsystem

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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * Relative widths of the fake tabs. Real tab labels are words of different lengths
 * ("Map", "Vending machines"), so equal-width bars would read as a segmented control rather than
 * as the scrollable tab row that is about to replace them. Weights - not fixed widths - because
 * the strip must never overflow the pane it is measured in.
 */
private val SkeletonTabWeights = listOf(1f, 1.35f, 0.85f, 1.15f)

/**
 * Heights of the fake section cards. Monument sections genuinely differ in size (a two-row
 * renting card next to a card holding a 240.dp preview image), so a stack of identical blocks
 * would set the wrong expectation for what lands when the data arrives.
 */
private val SkeletonCardHeights = listOf(148.dp, 96.dp, 196.dp, 120.dp)

private val SkeletonTabHeight = 36.dp

/**
 * Loading placeholder for the monument details screen.
 *
 * The details screen used to show a bare centred `LoadingIndicator` on an otherwise empty pane
 * while the list screen it was opened from had a full shimmer, so opening a monument read as the
 * screen having nothing rather than as it still filling in. This mirrors
 * [ItemDetailsShimmer] and reproduces the two things the loaded screen is made of - the tab strip
 * and a column of [MonumentSectionCard]s - so the layout does not jump when the state flips.
 */
@Composable
fun MonumentDetailsShimmer(modifier: Modifier = Modifier) {
    val cardShape = MonumentSectionCardDefaults.shape
    // A plain Column with a bounded height measures every row after the available space runs out
    // with a zero-height constraint, so the tail blocks collapse onto one another. LazyColumn
    // only composes what actually fits, so the skeleton can never overflow itself.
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
        item(key = "tabs", contentType = "tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clipToBounds(),
                horizontalArrangement = Arrangement.spacedBy(spacing.medium),
            ) {
                SkeletonTabWeights.forEach { weight ->
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .height(SkeletonTabHeight)
                            .clip(MaterialTheme.shapes.extraSmall)
                            .shimmer()
                    )
                }
            }
        }
        items(
            count = SkeletonCardHeights.size,
            key = { index -> "card-$index" },
            contentType = { "card" },
        ) { index ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SkeletonCardHeights[index])
                    .clip(cardShape)
                    .shimmer()
            )
        }
    }
}
