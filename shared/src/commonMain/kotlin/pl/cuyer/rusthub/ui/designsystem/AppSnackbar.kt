package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

/**
 * The app's snackbar: Material's own, with the action beside the message while the two fit on
 * one line, and on a line of its own once they do not.
 *
 * Which of the two it is gets measured here. It used to be a flag on every event, and four of
 * the hundred-odd events set it, so most long messages were squeezed into a narrow column beside
 * their button. The sender cannot know anyway: it depends on the language, the font scale and
 * the width of the window.
 *
 * The colours are Material's inverse trio. A page surface with that trio's action on it measured
 * 1.40:1; this pairing gives 12.61:1 for the message, 8.89:1 for the action, and a bar that
 * floats above the page.
 */
@Composable
internal fun AppSnackbar(snackbarData: SnackbarData, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val messageStyle = MaterialTheme.typography.bodyMedium
    val actionStyle = MaterialTheme.typography.labelLarge
    BoxWithConstraints(modifier) {
        val message = snackbarData.visuals.message
        val action = snackbarData.visuals.actionLabel
        val stacksAction = action != null && with(LocalDensity.current) {
            snackbarStacksAction(
                messageWidth = textMeasurer.lineWidth(message, messageStyle),
                actionWidth = maxOf(
                    textMeasurer.lineWidth(action, actionStyle) + ActionPadding.roundToPx(),
                    ButtonDefaults.MinWidth.roundToPx(),
                ),
                rowWidth = (min(maxWidth - RowMargins, RowMaxWidth) - MessageGap).roundToPx(),
            )
        }
        Snackbar(snackbarData = snackbarData, actionOnNewLine = stacksAction)
    }
}

/**
 * Whether a message needs the whole row, in pixels: it does once it is wider than what the
 * action leaves of [rowWidth].
 */
internal fun snackbarStacksAction(messageWidth: Int, actionWidth: Int, rowWidth: Int): Boolean =
    messageWidth > rowWidth - actionWidth

private fun TextMeasurer.lineWidth(text: String, style: TextStyle): Int =
    measure(text = text, style = style, softWrap = false, maxLines = 1).size.width

// Material's one-row snackbar, which has no measure to ask: 12 dp round it, 16 dp before the
// message, 8 dp after it and 8 dp after the action, at most 600 dp of content.
private val RowMargins = 48.dp
private val RowMaxWidth = 600.dp
private val MessageGap = 8.dp

/** A text button's padding on both sides of its label. */
private val ActionPadding = 24.dp
