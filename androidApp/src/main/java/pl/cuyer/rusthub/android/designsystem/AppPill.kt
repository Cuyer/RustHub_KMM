package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import pl.cuyer.rusthub.android.theme.spacing

@Composable
fun AppPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Text(
            text = text,
            style = textStyle,
            modifier = Modifier.padding(
                horizontal = spacing.xmedium,
                vertical = spacing.xsmall,
            ),
        )
    }

    if (onClick == null) {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            content = content,
        )
    }
}
