package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * Skeleton for the server details page.
 *
 * Replaces a single centred spinner, which said "something is happening" but not *what* - the
 * page arrives as a wipe hero over three stacked fact cards, and a skeleton in that shape lets a
 * reader park their eyes where the number they came for will land. Mirrors [ItemDetailsShimmer]:
 * a `LazyColumn` rather than a plain one, so a short pane composes only the blocks that fit
 * instead of measuring the tail rows at zero height and drawing them across each other.
 */
@Composable
fun ServerDetailsShimmer(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .clearAndSetSemantics {},
        contentPadding = PaddingValues(
            horizontal = spacing.xmedium,
            vertical = spacing.xxmedium,
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
        userScrollEnabled = false,
    ) {
        item(key = "hero", contentType = "hero") {
            ServerDetailsShimmerCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
                ) {
                    ShimmerBar(modifier = Modifier.weight(1f), height = HeroFigureHeight)
                    ShimmerBar(modifier = Modifier.weight(1f), height = HeroFigureHeight)
                }
                ShimmerBar(modifier = Modifier.fillMaxWidth(), height = RailHeight)
            }
        }
        items(
            count = SECTION_COUNT,
            key = { index -> "section-$index" },
            contentType = { "section" },
        ) {
            ServerDetailsShimmerCard {
                // The filled header band the real card carries, so the skeleton has the same
                // silhouette instead of an undifferentiated stack of bars.
                ShimmerBar(modifier = Modifier.fillMaxWidth(0.45f), height = HeaderHeight)
                repeat(SECTION_ROW_COUNT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
                    ) {
                        repeat(2) {
                            ShimmerBar(modifier = Modifier.weight(1f), height = CellHeight)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerDetailsShimmerCard(content: @Composable () -> Unit) {
    MonumentSectionCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
        ) {
            content()
        }
    }
}

@Composable
private fun ShimmerBar(
    height: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(MaterialTheme.shapes.extraSmall)
            .shimmer()
    )
}

private const val SECTION_COUNT = 3
private const val SECTION_ROW_COUNT = 2
private val HeroFigureHeight = 44.dp
private val RailHeight = 8.dp
private val HeaderHeight = 24.dp
private val CellHeight = 52.dp
