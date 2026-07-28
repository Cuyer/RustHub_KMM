package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Shared defaults for RustHub's dense, low-elevation data lists. */
object AppListItemDefaults {
    val Gap = 8.dp

    val ContentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun shapes(): ListItemShapes = ListItemDefaults.shapes(
        shape = MaterialTheme.shapes.extraSmall,
        selectedShape = MaterialTheme.shapes.medium,
        pressedShape = MaterialTheme.shapes.large,
        focusedShape = MaterialTheme.shapes.medium,
        hoveredShape = MaterialTheme.shapes.small,
        draggedShape = MaterialTheme.shapes.extraLarge,
    )

    @Composable
    fun colors(
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    ): ListItemColors = ListItemDefaults.colors(
        containerColor = containerColor,
        draggedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

/**
 * Interactive Material 3 expressive list item using the non-deprecated API. Press, focus and drag
 * states morph through the sharper RustHub shape scale.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppListItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    verticalAlignment: Alignment.Vertical = ListItemDefaults.verticalAlignment(),
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    colors: ListItemColors = AppListItemDefaults.colors(),
    contentPadding: PaddingValues = AppListItemDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    ListItem(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        verticalAlignment = verticalAlignment,
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
        shapes = AppListItemDefaults.shapes(),
        colors = colors,
        elevation = ListItemDefaults.elevation(),
        contentPadding = contentPadding,
        content = content,
    )
}

/** Non-interactive companion for static detail rows and skeletons. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppListItem(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    verticalAlignment: Alignment.Vertical = ListItemDefaults.verticalAlignment(),
    colors: ListItemColors = AppListItemDefaults.colors(),
    contentPadding: PaddingValues = AppListItemDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    ListItem(
        modifier = modifier,
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        verticalAlignment = verticalAlignment,
        shapes = AppListItemDefaults.shapes(),
        colors = colors,
        elevation = ListItemDefaults.elevation(),
        contentPadding = contentPadding,
        content = content,
    )
}
