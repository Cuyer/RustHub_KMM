package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.remember
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.none
import pl.cuyer.rusthub.ui.theme.GeneBeneficialContainer
import pl.cuyer.rusthub.ui.theme.GeneBeneficialContainerSelected
import pl.cuyer.rusthub.ui.theme.GeneHarmfulContainer
import pl.cuyer.rusthub.ui.theme.GeneHarmfulContainerSelected
import pl.cuyer.rusthub.ui.theme.GeneOnContainer
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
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

// The interactive chips are the whole input surface of the farming calculator —
// six draft slots, five keypad keys and tap-to-cycle on every clone row — so
// they carry the 48dp minimum target rather than relying on the row they land
// in being wide enough. Rows that cannot fit six of them scroll (see
// [GeneStringRow]); shrinking the chip was never actually an option, because
// Material's minimumInteractiveComponentSize reports 48dp regardless and the
// row simply overflowed instead.
private val GeneChipMinSize = 48.dp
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

/** [GeneChipColors] resolved to the values actually handed to the Surface. */
@Immutable
private data class GeneChipAppearance(
    val container: Color,
    val content: Color,
    val border: Color,
    val borderWidth: Dp,
)

/**
 * The chip's current appearance, animated only when it can actually change.
 *
 * A read-only chip has no state to transition between, and reduced motion asks
 * for no transition at all, so both take the snapped branch and allocate no
 * Animatables. That matters at the scale this is used: a twenty-clone plan puts
 * 120 chips on screen, and animating all four properties unconditionally meant
 * 480 Animatables running for a screen where only the six draft slots and five
 * keypad keys can ever change.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun geneChipAppearance(
    target: GeneChipColors,
    selected: Boolean,
    animated: Boolean,
): GeneChipAppearance {
    val targetBorderWidth = if (selected) GeneChipSelectedBorder else GeneChipBorder
    if (!animated) {
        return GeneChipAppearance(
            container = target.container,
            content = target.content,
            border = target.border,
            borderWidth = targetBorderWidth,
        )
    }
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
        targetValue = targetBorderWidth,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "gene_chip_border_width",
    )
    return GeneChipAppearance(
        container = containerColor,
        content = contentColor,
        border = borderColor,
        borderWidth = borderWidth,
    )
}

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
    val appearance = geneChipAppearance(
        target = target,
        selected = selected,
        // Cheap to read per chip: both actuals keep a single process-wide
        // observer, so this is a plain snapshot read rather than a
        // registration. Read here so chips built outside GeneStringRow -
        // the draft row and the keypad - honour the setting too.
        animated = onClick != null && !prefersReducedMotion(),
    )
    val emptyLabel = stringResource(SharedRes.strings.none)
    val description = gene?.symbol?.toString() ?: emptyLabel
    val chipContent: @Composable () -> Unit = {
        GeneSlotBox {
            gene?.let {
                Text(
                    text = it.symbol.toString(),
                    style = MaterialTheme.typography.titleMedium,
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
            color = appearance.container,
            contentColor = appearance.content,
            border = BorderStroke(appearance.borderWidth, appearance.border),
            content = chipContent,
        )
    } else {
        // The keypad key. Expressive where the theme allows it: the corners
        // morph on the fast spatial spring (a step rounder when selected, the
        // press shape while held, the way appButtonShapes presses) and the key
        // squashes under the finger; the silhouette stays square at rest.
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val reduceMotion = prefersReducedMotion()
        val haptics = LocalHapticFeedback.current
        val restingCorner = if (selected) GeneKeySelectedCorner else GeneKeyCorner
        val corner by animateDpAsState(
            targetValue = if (pressed && !reduceMotion) GeneKeyPressedCorner else restingCorner,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "gene_key_corner",
        )
        val squash by animateFloatAsState(
            targetValue = if (pressed && !reduceMotion) GeneKeyPressedScale else 1f,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "gene_key_squash",
        )
        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
            modifier = modifier
                .graphicsLayer {
                    scaleX = squash
                    scaleY = squash
                }
                .semantics {
                    contentDescription = description
                    this.selected = selected
                },
            interactionSource = interaction,
            shape = RoundedCornerShape(corner),
            color = appearance.container,
            contentColor = appearance.content,
            border = BorderStroke(appearance.borderWidth, appearance.border),
            content = chipContent,
        )
    }
}

private val GeneKeyCorner = 4.dp
private val GeneKeySelectedCorner = 6.dp
private val GeneKeyPressedCorner = 12.dp
private const val GeneKeyPressedScale = 0.92f

/**
 * The six genes of a concrete genome, each at the full 48dp target.
 *
 * The row scrolls rather than dividing its width six ways. `weight(1f)` handed
 * each chip an exact ~46dp on a 360dp phone, but a clickable Surface carries
 * `minimumInteractiveComponentSize`, which reports `max(width, 48.dp)` without
 * coercing back into the incoming constraints — so the chips reported 48dp
 * anyway and overflowed the row by about 12dp, worse on 320dp or in split
 * screen. Scrolling keeps the genome on one line (wrapping "GGYYHW" 5+1 reads
 * as two genomes) and keeps every chip at a real 48dp.
 */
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
        }.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        genome.genes.forEachIndexed { slot, gene ->
            GeneChip(
                gene = gene,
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
        // Same geometry as [GeneStringRow] — the two are rendered one above the
        // other, so a genome and its prediction have to line up slot for slot.
        modifier = modifier
            .clearAndSetSemantics { contentDescription = description }
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        predicted.slots.forEach { slot ->
            GeneOutcomeChip(outcome = slot)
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
