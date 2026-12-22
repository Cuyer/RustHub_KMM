package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import pl.cuyer.rusthub.ui.theme.labelAccentColor
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appElevatedCardElevation
import pl.cuyer.rusthub.ui.theme.spacing

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppLabel(
    modifier: Modifier = Modifier,
    text: String,
    /** Decorative mark before [text], tinted primary; the text carries the meaning. */
    icon: ImageVector? = null,
    /** A step smaller, for a card that shows a server in little room. */
    isDense: Boolean = false,
) {
    // The accent stripe is drawn, not laid out: the previous VerticalDivider needed
    // `height(IntrinsicSize.Max)` on the card to be given a height, which cost an extra
    // intrinsic measure pass per label — paid by every tag on every server row of the main
    // list. A drawBehind covers the same pixels for one draw call and no extra measuring.
    val stripeWidth = spacing.xsmall
    val sidePadding = if (isDense) spacing.xmedium else spacing.medium
    // Resolved here, not inside drawBehind: that lambda runs in the draw phase,
    // which is not a composable context.
    val stripeColor = labelAccentColor()
    ElevatedCard(
        modifier = modifier,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = contentColorFor(MaterialTheme.colorScheme.surfaceContainer)
        ),
        elevation = appElevatedCardElevation(),
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Row(
            modifier = Modifier
                .drawBehind {
                    val stripe = stripeWidth.toPx()
                    val left = if (layoutDirection == LayoutDirection.Rtl) {
                        size.width - stripe
                    } else {
                        0f
                    }
                    drawRect(
                        color = stripeColor,
                        topLeft = Offset(left, 0f),
                        size = Size(stripe, size.height),
                    )
                }
                .padding(vertical = spacing.small)
                .padding(start = stripeWidth + sidePadding, end = sidePadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                style = if (isDense) {
                    MaterialTheme.typography.labelMediumEmphasized
                } else {
                    MaterialTheme.typography.labelLargeEmphasized
                },
                text = text
            )
        }
    }
}

@Composable
private fun LabelPreview() {
    RustHubTheme {
        AppLabel(
            text = "Monthly"
        )
    }
}
