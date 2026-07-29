package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.android.theme.spacing

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ItemListItemShimmer(modifier: Modifier = Modifier) {
    AppListItem(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
        // The app background fades into surfaceContainer, which is also the normal list-item
        // color. Use a distinct tone so the LazyColumn gap stays visible over the whole screen.
        colors = AppListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
        overlineContent = {
            Box(
                // Real text carries its own line-height leading; a bare bar does
                // not, so without this the three bars butt together and read as
                // one block.
                modifier = Modifier
                    .padding(vertical = spacing.xxsmall)
                    .fillMaxWidth(0.28f)
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
        supportingContent = {
            Box(
                modifier = Modifier
                    .padding(vertical = spacing.xxsmall)
                    .fillMaxWidth(0.72f)
                    .height(14.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = spacing.xxsmall)
                .fillMaxWidth(0.58f)
                .height(20.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
    }
}
