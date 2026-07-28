package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.android.designsystem.DetailsRow
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.presentation.model.DetailUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MonumentAttributesPage(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = modifier
            .padding(appDetailsContentPadding())
            .verticalScroll(scrollState)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        MonumentAttributesCard(
            details = details,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xmedium)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonumentAttributesCard(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = spacing.xmedium,
                vertical = spacing.medium
            )
        ) {
            DetailsRow(
                maxItemsInColumn = 5,
                details = details
            )
        }
    }
}

@Preview
@Composable
private fun MonumentAttributesPagePreview() {
    RustHubTheme {
        MonumentAttributesPage(
            details = persistentListOf(
                DetailUi("Type", "Large"),
                DetailUi("Safe zone", "No"),
                DetailUi("Recyclers", "2"),
                DetailUi("Barrels", "18"),
                DetailUi("Crates", "9"),
                DetailUi("Scientists", "12"),
                DetailUi("Max radiation", "25"),
                DetailUi("Tunnel entrance", "Yes")
            )
        )
    }
}
