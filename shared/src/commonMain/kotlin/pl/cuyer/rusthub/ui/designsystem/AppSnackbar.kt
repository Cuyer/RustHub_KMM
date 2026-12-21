package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's snackbar. Its action sits beside the message while the message fits there in
 * [MAX_LINES_BESIDE_ACTION] lines, and moves under it once it would not. That is measured, not
 * chosen by the sender: the same message is short in one language, window or font size and long
 * in another.
 *
 * A snackbar has to read as a layer above the page, and its action has to read as a control.
 * surfaceContainerLow is a page surface: against the sand background it barely separated, and
 * the action inherited inversePrimary - a colour meant for an inverted surface - which measured
 * 1.40:1 on it, far under the 4.5:1 floor and effectively invisible. The inverse trio is the
 * pairing Material designs for this: 12.61:1 for the label and 8.89:1 for the action, and a
 * dark bar that clearly floats.
 */
@Composable
fun AppSnackbar(snackbarData: SnackbarData, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        Snackbar(
            snackbarData = snackbarData,
            actionOnNewLine = isActionBelowMessage(
                message = snackbarData.visuals.message,
                actionLabel = snackbarData.visuals.actionLabel,
                availableWidth = maxWidth,
            ),
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = MaterialTheme.colorScheme.inversePrimary,
        )
    }
}

@Composable
private fun isActionBelowMessage(
    message: String,
    actionLabel: String?,
    availableWidth: Dp,
): Boolean {
    if (actionLabel == null) return false
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The styles Material's Snackbar gives its message and its action.
    val messageStyle = MaterialTheme.typography.bodyMedium
    val actionStyle = MaterialTheme.typography.labelLarge
    return remember(
        message, actionLabel, availableWidth, textMeasurer, density, messageStyle, actionStyle,
    ) {
        with(density) {
            val actionWidth = textMeasurer
                .measure(text = actionLabel, style = actionStyle, maxLines = 1)
                .size.width.toDp() + ActionPadding
            val rowWidth = (availableWidth - RowPadding).coerceAtMost(RowMaxWidth)
            val messageWidth = rowWidth - actionWidth.coerceAtLeast(ActionMinWidth) - MessageGap
            textMeasurer.measure(
                text = message,
                style = messageStyle,
                constraints = Constraints(maxWidth = messageWidth.roundToPx().coerceAtLeast(0)),
            ).lineCount > MAX_LINES_BESIDE_ACTION
        }
    }
}

private const val MAX_LINES_BESIDE_ACTION = 2

// Material's one-row Snackbar: 12 dp around it, 16 dp before the message, 8 dp after the
// action, 8 dp between them, and a text button's own padding and minimum width.
private val RowPadding = 48.dp
private val RowMaxWidth = 600.dp
private val MessageGap = 8.dp
private val ActionPadding = 24.dp
private val ActionMinWidth = 58.dp
