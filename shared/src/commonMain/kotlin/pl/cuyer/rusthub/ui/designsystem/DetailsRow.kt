package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.presentation.model.DetailUi

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailsRow(
    details: ImmutableList<DetailUi>,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(spacing.xmedium),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        details.forEach { detail ->
            key(detail.title) {
                // Label and value are two Text nodes. Without the merge each
                // metric is two separate TalkBack stops and the label is read
                // with no connection to the number that follows it.
                Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
                    Text(
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        text = detail.title + ": "
                    )
                    Text(
                        style = MaterialTheme.typography.bodySmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        text = detail.value
                    )
                }
            }
        }
    }
}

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
