package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * Shared tokens for [MonumentSectionCard].
 *
 * Kept in an object so a page that needs the raw shape - to clip a sibling, or to shape a
 * skeleton that stands in for a card - reads the same value the card itself uses instead of
 * re-deriving it.
 */
object MonumentSectionCardDefaults {

    /**
     * The one corner radius every monument container uses.
     *
     * `largeIncreased` is 10.dp in [pl.cuyer.rusthub.ui.theme.RustHubTheme] and, until this card
     * existed, nothing referenced it. The ten monument sub-pages had drifted onto two different
     * containers (an `ElevatedCard` on vending machines, hand-rolled `Surface`es everywhere else)
     * that all pinned themselves to `extraSmall` - 2.dp, the app's *smallest* radius, meant for
     * chips and inline bars. That made a full-width section read as flat as a text field, so the
     * pages had no visible grouping at all. Naming the radius here is what keeps the ten pages
     * from drifting apart again.
     */
    val shape: Shape
        @OptIn(ExperimentalMaterial3ExpressiveApi::class)
        @Composable get() = MaterialTheme.shapes.largeIncreased
}

/**
 * The container every monument detail sub-page is built from.
 *
 * A deliberately thin wrapper over [Surface]: it carries the shared shape and the default tonal
 * pair, and passes `content` straight through rather than wrapping it in a layout of its own.
 * Several call sites depend on receiving the card's constraints directly - the puzzle sections
 * paint an accent stripe sized to their own bounds, and the map and preview images fill the
 * card's width - so an intermediate `Column` here would silently shrink-wrap them.
 *
 * Colours stay per-call-site parameters on purpose. The pages already use tone to separate a
 * section from the rows inside it (`surfaceContainer` for the section, `surfaceContainerHigh` for
 * the rows it holds); unifying the *shape* is what was missing, not the palette.
 *
 * One rule for anything placed inside: rules between rows are **full-bleed**. They used to carry
 * a 76.dp start inset so they began under the row text rather than under its icon, which is
 * correct for rows on a flat background but wrong here - inside a rounded card a rule that stops
 * short of both the card edge and the corner radius reads as a stray line rather than as a row
 * separator, and every one of these cards already puts a full-bleed rule under its own header
 * row, so the inset ones contradicted the rule directly above them. They cannot simply be dropped
 * either: a card and the rows it holds are often the same tone, so the rule is the only thing
 * separating them.
 */
@Composable
fun MonumentSectionCard(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shape: Shape = MonumentSectionCardDefaults.shape,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = color,
        contentColor = contentColor,
        shape = shape,
        content = content,
    )
}
