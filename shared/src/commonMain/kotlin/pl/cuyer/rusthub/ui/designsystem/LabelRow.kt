package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing

@Composable
fun LabelRow(
    modifier: Modifier = Modifier,
    labels: ImmutableList<String>
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight(),
        verticalArrangement = Arrangement.spacedBy(space = spacing.xsmall, alignment = Alignment.Top),
        horizontalArrangement = Arrangement.spacedBy(space = spacing.small, alignment = Alignment.Start)
    ) {
        labels.forEachIndexed { index, label ->
            key("$label-$index") {
                AppLabel(
                    text = label.uppercase()
                )
            }
        }
    }
}

@Composable
private fun LabelRowPreview() {
    RustHubTheme() {
        LabelRow(
            labels = persistentListOf(
                "Monthly",
                "Weekly"
            )
        )
    }
}
