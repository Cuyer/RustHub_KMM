package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * Shared tokens for [FarmingSectionCard].
 *
 * Named here rather than inlined so the two call sites that cannot use the card
 * itself - the swipe-to-dismiss clone row, which has to clip *outside* its list
 * item, and the skeleton that stands in for it - clip to the same radius the
 * cards use instead of re-deriving one.
 */
object FarmingSectionCardDefaults {

    /**
     * The one corner radius every farming container uses.
     *
     * The breeding calculator was the last screen still pinning every container
     * to `shapes.extraSmall` - 2.dp, the app's *smallest* radius, meant for
     * chips and inline bars. Eight surfaces stacked in one scrolling column at
     * that radius (gene entry, the clone rows, the target block, the solve
     * panel, two warning banners, the plan summary and one card per generation)
     * read as an undifferentiated column of slabs: nothing said where one thing
     * ended and the next began. `largeIncreased` (10.dp) is what the monument
     * ([MonumentSectionCardDefaults]), item and settings ([SettingsGroupDefaults])
     * surfaces already moved to, so this is farming joining a vocabulary that
     * exists rather than inventing a ninth one.
     */
    val shape: Shape
        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
        @Composable get() = MaterialTheme.shapes.largeIncreased

    /**
     * The radius reserved for the one container that outranks its siblings.
     *
     * Used by the breeding plan's summary. A plan renders as a summary followed
     * by one card per generation, and while all of them shared [shape] and one
     * tone the *answer* was a box indistinguishable from step three of the
     * instructions. `extraLargeIncreased` (14.dp) is one step past the section
     * radius and the roundest step `Theme.kt` declares, so paired with a tone
     * above its siblings it separates the outcome from the detail without
     * turning the app's square silhouette into a pill.
     */
    val headlineShape: Shape
        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
        @Composable get() = MaterialTheme.shapes.extraLargeIncreased
}

/**
 * The container every section of the breeding calculator is built from.
 *
 * Unlike [MonumentSectionCard], which passes its content straight through, this
 * one supplies the padded [Column] as well. Every farming section was already
 * `Surface { Column(padding(medium), spacedBy(xmedium)) { ... } }` - six copies
 * of the same three lines - and the sections that drifted (the target block had
 * no container at all) drifted precisely because there was nothing to copy from.
 * Folding the body in means a new section is one call and cannot come out a
 * different shape, tone or rhythm than its neighbours.
 *
 * The two warning banners are a Row rather than a Column of items; they simply
 * put that Row inside the supplied Column, which costs nothing and keeps their
 * padding identical to every other section's.
 */
@Composable
fun FarmingSectionCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = FarmingSectionCardDefaults.shape,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = color,
        contentColor = contentColor,
    ) {
        Column(
            modifier = Modifier.padding(spacing.medium),
            verticalArrangement = Arrangement.spacedBy(spacing.xmedium),
            content = content,
        )
    }
}
