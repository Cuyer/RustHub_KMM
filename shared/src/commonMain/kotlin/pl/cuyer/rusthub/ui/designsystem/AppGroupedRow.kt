package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * One navigational row of a grouped list, such as a [SettingsGroup].
 *
 * Calls Material's `ListItem` directly rather than [AppListItem] because the
 * corner treatment has to vary with [position] — that is the whole point of a
 * grouped container — and [AppListItem] pins one shape for every row in the app.
 * The rest of the configuration mirrors [AppListItemDefaults] so a settings row
 * still measures, pads and presses like every other list row.
 *
 * @param position where this row sits in its group; picks the resting corners.
 * @param icon optional leading icon.
 * @param label optional pill shown before the trailing icon, e.g. the active plan.
 * @param shape overrides the positional silhouette for a row that must stand
 *   apart from its neighbours.
 * @param headlineStyle overrides the headline type, for rows that outrank the
 *   others in the same group.
 * @param trailingIcon the row's end; a chevron by default, for rows that open
 *   something.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppGroupedRow(
    position: SettingsRowPosition,
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    supportingText: String? = null,
    label: String? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = Color.Unspecified,
    shape: Shape? = null,
    headlineStyle: TextStyle? = null,
    modifier: Modifier = Modifier,
    trailingIcon: @Composable () -> Unit = {
        Icon(
            imageVector = Icons.AutoMirrored.Default.ArrowRight,
            contentDescription = null,
        )
    },
) {
    ListItem(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = AppListItemDefaults.MinHeight),
        leadingContent = icon?.let {
            {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                )
            }
        },
        trailingContent = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xxmedium),
            ) {
                label?.let {
                    AppPill(
                        text = it,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        textStyle = MaterialTheme.typography.labelMediumEmphasized,
                    )
                }
                trailingIcon()
            }
        },
        supportingContent = supportingText?.let { support ->
            {
                Text(
                    text = support,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        shapes = SettingsGroupDefaults.rowShapes(position = position, shape = shape),
        // A row carrying its own tonal role pins every content slot to the
        // matching "on" colour; an ordinary row keeps Material's hierarchy and
        // its disabled palette, which the rewarded-ad row genuinely uses.
        colors = if (contentColor == Color.Unspecified) {
            SettingsGroupDefaults.rowColors(containerColor = containerColor)
        } else {
            SettingsGroupDefaults.emphasisRowColors(
                containerColor = containerColor,
                contentColor = contentColor,
            )
        },
        elevation = ListItemDefaults.elevation(),
        contentPadding = AppListItemDefaults.ContentPadding,
    ) {
        Text(
            text = text,
            style = headlineStyle ?: LocalTextStyle.current,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
