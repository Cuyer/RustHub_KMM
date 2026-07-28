package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.android.designsystem.AppMetricGrid
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appDetailsContentPadding
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.presentation.model.DetailUi

@Composable
fun MonumentAttributesPage(
    details: ImmutableList<DetailUi>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(appDetailsContentPadding()),
    ) {
        AppMetricGrid(
            details = details,
            modifier = Modifier.padding(horizontal = spacing.xmedium),
        )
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
