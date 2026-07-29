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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentListItemShimmer(modifier: Modifier = Modifier) {
    AppListItem(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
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
                // Stands in for the leading real text carries in its line
                // height, so the bars keep a visible gap between them.
                modifier = Modifier
                    .padding(vertical = spacing.xxsmall)
                    .fillMaxWidth(0.3f)
                    .height(10.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
        supportingContent = {
            Box(
                modifier = Modifier
                    .padding(vertical = spacing.xxsmall)
                    .fillMaxWidth(0.65f)
                    .height(14.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .shimmer()
            )
        },
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = spacing.xxsmall)
                .fillMaxWidth(0.55f)
                .height(20.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .shimmer()
        )
    }
}

@Preview
@Composable
private fun MonumentListItemShimmerPreview() {
    RustHubTheme {
        MonumentListItemShimmer()
    }
}
