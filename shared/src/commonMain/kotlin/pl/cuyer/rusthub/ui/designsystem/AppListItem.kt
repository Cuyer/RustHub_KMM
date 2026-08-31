package pl.cuyer.rusthub.ui.designsystem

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
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ): ListItemColors = ListItemDefaults.colors(
        containerColor = containerColor,
        draggedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    /**
     * [colors] with every disabled slot pinned to its enabled value.
     *
     * Lets the static overload pass `enabled = false` — which is what stops
     * `ListItem` publishing an onClick action and painting a ripple — without
     * the greyed-out content that normally comes with it. Mirrored from the
     * resolved enabled colours rather than restated, so it cannot drift.
     */
    @Composable
    fun staticColors(
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ): ListItemColors {
        val base = colors(containerColor)
        return base.copy(
            disabledContainerColor = base.containerColor,
            disabledContentColor = base.contentColor,
            disabledLeadingContentColor = base.leadingContentColor,
            disabledTrailingContentColor = base.trailingContentColor,
            disabledOverlineContentColor = base.overlineContentColor,
            disabledSupportingContentColor = base.supportingContentColor,
        )
    }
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
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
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
    leadingContent: @Composable (() -> Unit)? = null,
    trailingContent: @Composable (() -> Unit)? = null,
    overlineContent: @Composable (() -> Unit)? = null,
    supportingContent: @Composable (() -> Unit)? = null,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    colors: ListItemColors = AppListItemDefaults.staticColors(),
    contentPadding: PaddingValues = AppListItemDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    // CMP material3 alpha22 still has no non-interactive expressive ListItem
    // overload (arrives alpha23+), so the inert onClick stays for layout. But
    // passing `enabled = true` alongside it published a real onClick action and
    // painted a ripple, so TalkBack said "double tap to activate" on every
    // static spawn, NPC, CCTV, puzzle, clone and skeleton row - none of which do
    // anything. `enabled = false` suppresses both; [staticColors] pins the
    // disabled palette to the enabled one so nothing greys out.
    ListItem(
        onClick = {},
        modifier = modifier,
        enabled = false,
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
