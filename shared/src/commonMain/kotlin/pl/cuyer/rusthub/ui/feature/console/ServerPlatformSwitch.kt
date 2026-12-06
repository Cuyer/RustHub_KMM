package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console
import pl.cuyer.rusthub.pc
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.segmentPosition
import pl.cuyer.rusthub.ui.theme.spacing

/** PC | Console at the top of the server tab. Each side keeps its own search and filters. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ServerPlatformSwitch(
    showConsole: Boolean,
    onShowConsoleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = listOf(stringResource(SharedRes.strings.pc), stringResource(SharedRes.strings.console))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium, vertical = spacing.small),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        labels.forEachIndexed { index, label ->
            val isConsole = index == 1
            AppSegment(
                checked = showConsole == isConsole,
                onClick = { onShowConsoleChange(isConsole) },
                position = segmentPosition(index, labels.size),
                modifier = Modifier.weight(1f),
            ) {
                Text(label)
            }
        }
    }
}
