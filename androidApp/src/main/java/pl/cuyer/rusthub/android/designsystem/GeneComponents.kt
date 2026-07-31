package pl.cuyer.rusthub.android.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.theme.GeneBeneficialContainer
import pl.cuyer.rusthub.android.theme.GeneBeneficialContainerSelected
import pl.cuyer.rusthub.android.theme.GeneHarmfulContainer
import pl.cuyer.rusthub.android.theme.GeneHarmfulContainerSelected
import pl.cuyer.rusthub.android.theme.GeneOnContainer
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneOutcome
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome

// Rendering primitives for Rust plant genetics.
//
// Gene letters are game identifiers and are never translated, so colour carries the whole "is this
// plant any good" signal: beneficial genes take the primary roles, W/X the error roles. Both come
// from the active colour scheme rather than fixed greens and reds, so they survive dynamic colour
// and stay legible in either theme — which the fixed StatusOnline/StatusOffline tokens, scoped to
// server presence, would not.

private val GeneChipMinSize = 40.dp
private val GeneChipBorder = 1.dp
private val GeneChipSelectedBorder = 2.dp

/** The `?` of [PredictedGenome.display] — a slot that does not crossbreed at all. */
private const val UNCHANGED_SLOT = "?"

@Immutable
private data class GeneChipColors(
    val container: Color,
    val content: Color,
    val border: Color,
)

@Composable
private fun geneChipColors(gene: Gene?, selected: Boolean): GeneChipColors {
    val scheme = MaterialTheme.colorScheme
    return when {
        gene == null -> GeneChipColors(
            container = if (selected) scheme.surfaceContainerHighest else Color.Transparent,
            content = scheme.onSurfaceVariant,
            border = if (selected) scheme.primary else scheme.outlineVariant,
        )

        // Fixed colours rather than the primary/error roles: dynamic colour
        // retunes primary to the wallpaper, which would leave "good" genes some
        // arbitrary hue while "bad" ones stayed red.
        gene.isBeneficial -> GeneChipColors(
            container = if (selected) GeneBeneficialContainerSelected else GeneBeneficialContainer,
            content = GeneOnContainer,
            border = if (selected) GeneBeneficialContainerSelected else Color.Transparent,
        )

        else -> GeneChipColors(
            container = if (selected) GeneHarmfulContainerSelected else GeneHarmfulContainer,
            content = GeneOnContainer,
            border = if (selected) GeneHarmfulContainerSelected else Color.Transparent,
        )
    }
}

/**
 * One gene slot. Pass `null` for a slot the player has not filled in yet.
 *
 * Selection swaps the tonal container for a filled one instead of growing the corners, so the
 * chip keeps the square silhouette the theme asks for and reads its state through motion.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GeneChip(
    gene: Gene?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val target = geneChipColors(gene, selected)
    val containerColor by animateColorAsState(
        targetValue = target.container,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "gene_chip_container",
    )
    val contentColor by animateColorAsState(
        targetValue = target.content,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "gene_chip_content",
    )
    val borderColor by animateColorAsState(
        targetValue = target.border,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "gene_chip_border_color",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (selected) GeneChipSelectedBorder else GeneChipBorder,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "gene_chip_border_width",
    )
    val emptyLabel = stringResource(SharedRes.strings.none.resourceId)
    val description = gene?.symbol?.toString() ?: emptyLabel
    val chipContent: @Composable () -> Unit = {
        GeneSlotBox {
            gene?.let {
                Text(
                    text = it.symbol.toString(),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
    }

    if (onClick == null) {
        Surface(
            modifier = modifier.semantics(mergeDescendants = true) {
                contentDescription = description
            },
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(borderWidth, borderColor),
            content = chipContent,
        )
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.semantics {
                contentDescription = description
                this.selected = selected
            },
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            border = BorderStroke(borderWidth, borderColor),
            content = chipContent,
        )
    }
}

/** The six genes of a concrete genome, evenly sharing the available width. */
@Composable
fun GeneStringRow(
    genome: Genome,
    modifier: Modifier = Modifier,
    onGeneClick: ((slot: Int, gene: Gene) -> Unit)? = null,
) {
    // Spelled out so a screen reader says "G G Y" instead of trying to pronounce "GGY".
    val description = genome.genes.joinToString(" ") { it.symbol.toString() }
    Row(
        // Only flattened to a single label when the row is read-only; collapsing
        // the semantics of editable chips would hide them from a screen reader.
        modifier = if (onGeneClick == null) {
            modifier.clearAndSetSemantics { contentDescription = description }
        } else {
            modifier
        },
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        genome.genes.forEachIndexed { slot, gene ->
            GeneChip(
                gene = gene,
                modifier = Modifier.weight(1f),
                onClick = onGeneClick?.let { click -> { click(slot, gene) } },
            )
        }
    }
}

/**
 * A crossbreed prediction. Certain slots render as ordinary [GeneChip]s; ambiguous and unchanged
 * slots stay outlined so a player can tell at a glance which parts of the result are a gamble.
 */
@Composable
fun PredictedGenomeRow(predicted: PredictedGenome, modifier: Modifier = Modifier) {
    val description = predicted.slots.joinToString(" ") { slot ->
        if (slot.isUnchanged) {
            UNCHANGED_SLOT
        } else {
            slot.candidates.joinToString("/") { it.symbol.toString() }
        }
    }
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        predicted.slots.forEach { slot ->
            GeneOutcomeChip(outcome = slot, modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun GeneOutcomeChip(outcome: GeneOutcome, modifier: Modifier = Modifier) {
    val certain = outcome.certain
    if (certain != null) {
        GeneChip(gene = certain, modifier = modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val risky = outcome.canBeBad
    val text = if (outcome.isUnchanged) {
        UNCHANGED_SLOT
    } else {
        outcome.candidates.joinToString("") { it.symbol.toString() }
    }
    val description = if (outcome.isUnchanged) {
        UNCHANGED_SLOT
    } else {
        outcome.candidates.joinToString(" ") { it.symbol.toString() }
    }
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = description },
        shape = MaterialTheme.shapes.small,
        color = if (outcome.isUnchanged) Color.Transparent else scheme.surfaceContainerHighest,
        contentColor = when {
            outcome.isUnchanged -> scheme.onSurfaceVariant
            risky -> scheme.error
            else -> scheme.onSurface
        },
        border = BorderStroke(
            width = GeneChipBorder,
            color = if (risky) scheme.error else scheme.outlineVariant,
        ),
    ) {
        GeneSlotBox {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = spacing.xxsmall)
                    .clearAndSetSemantics { },
            )
        }
    }
}

@Composable
private fun GeneSlotBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.defaultMinSize(
            minWidth = GeneChipMinSize,
            minHeight = GeneChipMinSize,
        ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Preview
@Composable
private fun GeneChipPreview() {
    RustHubTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xsmall)) {
            GeneChip(gene = Gene.GROWTH)
            GeneChip(gene = Gene.WATER)
            GeneChip(gene = Gene.YIELD, selected = true, onClick = {})
            GeneChip(gene = null, onClick = {})
        }
    }
}

@Preview
@Composable
private fun GeneRowsPreview() {
    val genome = Genome.of(
        Gene.GROWTH,
        Gene.GROWTH,
        Gene.YIELD,
        Gene.YIELD,
        Gene.HARDINESS,
        Gene.WATER,
    )
    val predicted = PredictedGenome(
        persistentListOf(
            GeneOutcome.of(Gene.GROWTH),
            GeneOutcome(persistentListOf(Gene.GROWTH, Gene.YIELD)),
            GeneOutcome.Unchanged,
            GeneOutcome.of(Gene.YIELD),
            GeneOutcome(persistentListOf(Gene.HARDINESS, Gene.WATER)),
            GeneOutcome.of(Gene.EMPTY),
        )
    )
    RustHubTheme {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
            GeneStringRow(genome = genome)
            PredictedGenomeRow(predicted = predicted)
        }
    }
}
