package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.dismiss
import pl.cuyer.rusthub.ui.testing.TestTags

/**
 * The open sheet's content beside the board, from Medium width at any height (plan Ruling
 * 19): a bottom sheet on a phone on its side would cover most of the board. There the panel
 * gets little height, so every body it shows scrolls as a whole. Without [onClose] (the
 * simulation panel, which the top bar's ✕ ends) it has no close button.
 */
@Composable
internal fun EditorSidePanel(
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .width(SidePanelWidth)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .testTag(TestTags.ELECTRICITY_SHEET)
                .imePadding(),
        ) {
            if (onClose != null) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(SharedRes.strings.dismiss),
                        )
                    }
                }
            }
            content()
        }
    }
}

private val SidePanelWidth = 360.dp
