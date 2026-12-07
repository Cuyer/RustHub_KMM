package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import pl.cuyer.rusthub.ui.theme.spacing

/** A list's empty or error state: a kaomoji, what happened, and the one thing to do about it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ListStateMessage(
    icon: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .widthIn(max = SinglePaneListMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterVertically)
    ) {
        Text(
            // Decorative kaomoji. Without this a screen reader opens every empty
            // and error state with "left parenthesis, multiplication sign,
            // underscore..." before reaching the message that actually explains
            // what happened.
            modifier = Modifier.clearAndSetSemantics {},
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center
        )
        // Message before button, in both reading orders: the offer only makes
        // sense once you have been told why the screen is empty.
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        AppFilledButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
