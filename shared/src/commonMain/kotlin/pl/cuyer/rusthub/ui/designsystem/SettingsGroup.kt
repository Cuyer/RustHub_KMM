@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * Where a row sits inside its [SettingsGroup].
 *
 * The position is what turns a stack of isolated islands into one grouped
 * container: only the outer edges of the group carry the large radius, the
 * joins between rows stay square. Material calls this a segmented list.
 */
enum class SettingsRowPosition { FIRST, MIDDLE, LAST, ONLY }

/** Maps a row index within a group of [count] rows onto its [SettingsRowPosition]. */
fun settingsRowPosition(index: Int, count: Int): SettingsRowPosition = when {
    count <= 1 -> SettingsRowPosition.ONLY
    index == 0 -> SettingsRowPosition.FIRST
    index == count - 1 -> SettingsRowPosition.LAST
    else -> SettingsRowPosition.MIDDLE
}

/** Shape, colour and metric defaults shared by [SettingsGroup] and its rows. */
object SettingsGroupDefaults {

    /**
     * The gap between rows inside a group.
     *
     * Deliberately hairline: at 2 dp the group's own [containerShape] colour
     * shows through as a separator, which is how expressive divides rows —
     * a tonal seam rather than a rule.
     */
    val RowGap: Dp
        @Composable get() = spacing.xxsmall

    /** The outer container. `largeIncreased` (10 dp) is the group-level radius. */
    @Composable
    fun containerShape(): Shape = MaterialTheme.shapes.largeIncreased

    /**
     * The resting corner treatment for a row at [position].
     *
     * Derived from the theme's own scale rather than hard-coded dp so the app
     * keeps one shape vocabulary: `largeIncreased` on the edges that form the
     * group's silhouette, `extraSmall` on every edge that meets another row.
     */
    @Composable
    fun rowShape(position: SettingsRowPosition): Shape {
        val outer = MaterialTheme.shapes.largeIncreased
        val join = MaterialTheme.shapes.extraSmall
        return when (position) {
            SettingsRowPosition.ONLY -> outer
            SettingsRowPosition.FIRST -> outer.copy(
                bottomStart = join.bottomStart,
                bottomEnd = join.bottomEnd,
            )
            SettingsRowPosition.LAST -> outer.copy(
                topStart = join.topStart,
                topEnd = join.topEnd,
            )
            SettingsRowPosition.MIDDLE -> join
        }
    }

    /**
     * State shapes for one grouped row.
     *
     * Pass [shape] to override the resting silhouette for a row that must stand
     * apart from its neighbours (the subscription row does). Press morphs to
     * `extraLargeIncreased` rather than [AppListItemDefaults]' `large`: a
     * grouped row already rests at 10 dp, so pressing it towards 8 dp would
     * *unround* it and read as the row flinching away from the finger.
     */
    @Composable
    fun rowShapes(
        position: SettingsRowPosition,
        shape: Shape? = null,
    ): ListItemShapes = ListItemDefaults.shapes(
        shape = shape ?: rowShape(position),
        selectedShape = MaterialTheme.shapes.medium,
        pressedShape = MaterialTheme.shapes.extraLargeIncreased,
        focusedShape = MaterialTheme.shapes.medium,
        hoveredShape = MaterialTheme.shapes.large,
        draggedShape = MaterialTheme.shapes.extraLarge,
    )

    /**
     * The ordinary row palette: a raised island on the group's own container.
     *
     * Only the container is overridden, so Material keeps its content
     * hierarchy — `onSurface` headline over `onSurfaceVariant` support — and a
     * genuinely disabled row still renders dimmed, on the same island. Its
     * supporting line alone keeps its colour: that is where the row says why it
     * is off.
     */
    @Composable
    fun rowColors(
        containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ): ListItemColors = ListItemDefaults.colors(
        containerColor = containerColor,
        disabledContainerColor = containerColor,
        disabledSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    /**
     * The palette for a row that carries a tonal role of its own — the
     * subscription row on `primaryContainer`, the delete row on `errorContainer`.
     *
     * Every content slot is pinned to [contentColor] because Material's
     * defaults are computed against `surface`: left alone, the supporting line
     * and the icons would keep painting `onSurfaceVariant` on a tinted ground,
     * which is where these rows lose their contrast. On a tinted container the
     * tint *is* the emphasis, so a flat content colour is correct.
     */
    @Composable
    fun emphasisRowColors(
        containerColor: Color,
        contentColor: Color,
    ): ListItemColors = ListItemDefaults.colors(
        containerColor = containerColor,
        contentColor = contentColor,
        leadingContentColor = contentColor,
        trailingContentColor = contentColor,
        overlineContentColor = contentColor,
        supportingContentColor = contentColor,
    )
}

/**
 * Collects the rows of a [SettingsGroup].
 *
 * A plain builder rather than a `@Composable ColumnScope.() -> Unit`: a row's
 * corner treatment depends on how many siblings it has and where it sits among
 * them, and that is only knowable once every row has been declared. The lambda
 * handed to [row] is composable, so call sites keep reading `stringResource`
 * and `MaterialTheme` exactly as they did — same shape as `LazyListScope.item`.
 */
class SettingsGroupScope internal constructor() {
    internal val rows = mutableListOf<@Composable (SettingsRowPosition) -> Unit>()

    /** Declares one row; [content] receives the position it ended up in. */
    fun row(content: @Composable (SettingsRowPosition) -> Unit) {
        rows += content
    }
}

/**
 * One labelled, grouped block of settings rows.
 *
 * Expressive groups related controls into a single tonal container instead of
 * leaving each row as an isolated island, and lets the container — not a
 * drawn accent rail — do the grouping. The heading recedes to
 * `titleSmallEmphasized` on [MaterialTheme.colorScheme.onSurfaceVariant]
 * accordingly: it names a group the eye already sees, so it no longer has to
 * shout. `onSurfaceVariant` rather than the app's rust accent because this
 * label sits on `background`, where the accent's measured contrast ratios
 * (taken against `surfaceContainerLow`) do not apply.
 */
@Composable
fun SettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: SettingsGroupScope.() -> Unit,
) {
    val rows = SettingsGroupScope().apply(content).rows
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing.xxmedium),
    ) {
        Text(
            text = title,
            // On the Text, not a wrapper: the wrapper is a separate, unlabelled
            // node, so heading navigation used to land on the section and
            // announce nothing.
            modifier = Modifier
                .padding(horizontal = spacing.xmedium)
                .semantics { heading() },
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SettingsGroupDefaults.containerShape(),
            color = containerColor,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SettingsGroupDefaults.RowGap),
            ) {
                rows.forEachIndexed { index, rowContent ->
                    rowContent(settingsRowPosition(index, rows.size))
                }
            }
        }
    }
}
