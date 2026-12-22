package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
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

    /**
     * Minimum row height, whatever the number of text lines. Material3 1.13.0-alpha02 sizes
     * expressive list items by their lines (72 dp for a supporting line, 88 dp for three), which
     * grew every two-line row here by 12 dp; the rows keep the single 56 dp they were designed
     * with. A min height set by the caller wins over Material's line-based default.
     */
    val MinHeight = 56.dp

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
        // Material's default here is its own `surface`, which lit a disabled row up among its
        // neighbours and took the selected tint off a player already on the raid.
        disabledContainerColor = containerColor,
        draggedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    /**
     * Any [ListItemColors] with every disabled slot pinned to its enabled value.
     *
     * The static overload passes `enabled = false` — that is what stops
     * `ListItem` publishing an onClick action and painting a ripple — and
     * `enabled` selects nothing but which colour slot is read. Without this,
     * a static row renders in Material's disabled palette: onSurface at 38%,
     * which on a dark card is a flat grey. That is the difference between a row
     * that is merely inert and one that looks switched off.
     *
     * Applied *inside* the static overload rather than offered as an alternative
     * default, because several call sites pass `colors = colors(...)` explicitly
     * for a custom container — and any of those would otherwise have silently
     * greyed out. Mirrored from the resolved enabled values rather than
     * restated, so it cannot drift from [colors].
     */
    fun ListItemColors.withoutDisabledDimming(): ListItemColors = copy(
        disabledContainerColor = containerColor,
        disabledContentColor = contentColor,
        disabledLeadingContentColor = leadingContentColor,
        disabledTrailingContentColor = trailingContentColor,
        disabledOverlineContentColor = overlineContentColor,
        disabledSupportingContentColor = supportingContentColor,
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
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    colors: ListItemColors = AppListItemDefaults.colors(),
    contentPadding: PaddingValues = AppListItemDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    ListItem(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = AppListItemDefaults.MinHeight),
        enabled = enabled,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        verticalAlignment = verticalAlignment,
        onLongClick = onLongClick,
        onLongClickLabel = onLongClickLabel,
        shapes = AppListItemDefaults.shapes(),
        // Not un-dimmed here: this overload's `enabled` is a real state - a
        // monument row with no slug, say - and a disabled row should look it.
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
    colors: ListItemColors = AppListItemDefaults.colors(),
    contentPadding: PaddingValues = AppListItemDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    // Written against CMP material3 alpha22, which had no non-interactive
    // expressive ListItem overload (1.13.0-alpha02 has one), so the inert
    // onClick stays for layout. But
    // passing `enabled = true` alongside it published a real onClick action and
    // painted a ripple, so TalkBack said "double tap to activate" on every
    // static spawn, NPC, CCTV, puzzle, clone and skeleton row - none of which do
    // anything. `enabled = false` suppresses both, and because `enabled` selects
    // nothing but which colour slot is read, [withoutDisabledDimming] pins the
    // disabled palette to the enabled one so nothing greys out.
    ListItem(
        onClick = {},
        modifier = modifier.defaultMinSize(minHeight = AppListItemDefaults.MinHeight),
        enabled = false,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        overlineContent = overlineContent,
        supportingContent = supportingContent,
        verticalAlignment = verticalAlignment,
        shapes = AppListItemDefaults.shapes(),
        colors = with(AppListItemDefaults) { colors.withoutDisabledDimming() },
        elevation = ListItemDefaults.elevation(),
        contentPadding = contentPadding,
        content = content,
    )
}
