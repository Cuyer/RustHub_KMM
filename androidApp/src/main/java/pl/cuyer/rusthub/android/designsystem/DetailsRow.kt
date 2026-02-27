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
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.domain.model.Theme

@Composable
fun DetailsRow(
    details: () -> ImmutableMap<String, String>,
    maxItemsInColumn: Int = 3,
    maxLines: Int = 2
) {
    val sortedDetails = details().entries.sortedBy { it.key }
    FlowColumn(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        maxItemsInEachColumn = maxItemsInColumn,
        maxLines = maxLines,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        sortedDetails.forEach { entry ->
            key(entry.key) {
                Row {
                    Text(
                        style = MaterialTheme.typography.bodyLarge,
                        text = entry.key + ": "
                    )
                    Text(
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.primary
                        ),
                        text = entry.value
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
                details = {
                    persistentMapOf(
                        "Wipe" to "4hrs ago",
                        "Rating" to "72%",
                        "Cycle" to "6.8 days",
                        "Players" to "132/150",
                        "Map" to "Custom",
                        "Modded" to "Yes"
                    )
                }
            )
        }
    }
}
