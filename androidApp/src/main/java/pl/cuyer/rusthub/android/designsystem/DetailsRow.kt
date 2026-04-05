package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowColumn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.presentation.model.DetailUi

@Composable
fun DetailsRow(
    details: ImmutableList<DetailUi>,
    maxItemsInColumn: Int = 3,
    maxLines: Int = 2
) {
    FlowColumn(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        maxItemsInEachColumn = maxItemsInColumn,
        maxLines = maxLines,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        details.forEach { detail ->
            key(detail.title) {
                Row {
                    Text(
                        style = MaterialTheme.typography.bodyLarge,
                        text = detail.title + ": "
                    )
                    Text(
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.primary
                        ),
                        text = detail.value
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun DetailsRowPreview() {
    RustHubTheme() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            DetailsRow(
                details = persistentListOf(
                    DetailUi("Wipe", "4hrs ago"),
                    DetailUi("Rating", "72%"),
                    DetailUi("Cycle", "6.8 days"),
                    DetailUi("Players", "132/150"),
                    DetailUi("Map", "Custom"),
                    DetailUi("Modded", "Yes")
                )
            )
        }
    }
}
