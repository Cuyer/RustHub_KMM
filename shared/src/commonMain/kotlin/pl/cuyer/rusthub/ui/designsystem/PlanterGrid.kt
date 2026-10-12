package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.centre_any_plant
import pl.cuyer.rusthub.none
import pl.cuyer.rusthub.plant_nth
import pl.cuyer.rusthub.put_in_centre
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.domain.model.farming.BreedingStep
import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneOutcome
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import pl.cuyer.rusthub.domain.model.farming.PlantingOrder
import pl.cuyer.rusthub.domain.model.farming.PredictedGenome

private const val PLANTER_SIDE = 3
private const val PLANTER_CENTRE = GeneticsRules.LARGE_PLANTER_SLOTS / 2
private const val GENE_LINE_LENGTH = Gene.SLOTS / 2

private val PlanterCellBorder = 1.dp
private val PlanterCentreBorder = 2.dp
private val PlanterBadgePadding = 3.dp

/**
 * Square cells split whatever width they are given, so on a tablet the grid grew
 * to over a screen tall and the layout it exists to show could not be seen at
 * once. It is a diagram of nine plant slots, not content — it has a size that
 * reads well and no reason to exceed it. This is roughly what a phone gives it.
 */
private val PlanterMaxWidth = 360.dp

/**
 * Where donors go, in fill order: the four corners first, then the edges.
 *
 * All eight cells around the middle touch it, so any of them works as a donor —
 * but the corners are the only four that do not also touch *each other*. Filling
 * those first is what keeps a step of four donors or fewer from crossbreeding
 * its own donors, and that matters beyond tidiness: the plan is costed on the
 * donors surviving the round unchanged and being available for the next one.
 *
 * Past four there is no such layout, and the extra donors do change. The card
 * says so rather than pretending otherwise.
 */
private val DonorCells = intArrayOf(0, 2, 6, 8, 1, 3, 5, 7)

/**
 * A large planter as the player has to physically lay it out: donor slots around the middle plant
 * that receives the crossbreed.
 *
 * The middle is named whenever it is a choice: it sets the bar in every slot and keeps whatever the
 * donors cannot outweigh, so the plan picks a plant for it and the cell spells that plant out. A
 * step carrying no [BreedingStep.centre] falls back to "any plant", which is not the old
 * donors-only reading but its opposite — the donors outweigh everything a plant could hold there,
 * so the round comes out the same whatever goes in. Something still has to, because the crossbreed
 * rewrites a plant that is already in the ground.
 *
 * When [BreedingStep.plantingOrder] says order changes what the round rolls, donor cells carry the
 * position to plant them in. Which cell a donor sits in is not what the number means — every cell
 * around the middle touches it — so the numbers follow the fill order rather than the layout.
 *
 * Only the first [PlantingOrder.decisive] cells are numbered. A tie is settled the moment its gene
 * strictly exceeds every rival and nothing planted afterwards can overturn it, so the donors past
 * that point go in whenever — numbering all eight would read as an instruction where there is no
 * decision left to make. They still keep the cells the order put them in, because the plan needs
 * them all in the ground; they simply are not a sequence.
 *
 * Cells stay neutral and let the middle carry the emphasis through its border, so the error tint
 * on `W`/`X` letters keeps its contrast in every cell.
 */
@Composable
fun PlanterGrid(step: BreedingStep, modifier: Modifier = Modifier) {
    val order = step.plantingOrder?.takeIf { it.isWorthShowing }
    val donors = remember(step.donors, order) {
        (order?.plants ?: step.donors.flatMap { placement -> List(placement.count) { placement.genome } })
            .take(GeneticsRules.MAX_SUPPORTED_DONORS)
    }
    Column(
        modifier = modifier.widthIn(max = PlanterMaxWidth),
        verticalArrangement = Arrangement.spacedBy(spacing.xsmall),
    ) {
        repeat(PLANTER_SIDE) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xsmall),
            ) {
                repeat(PLANTER_SIDE) { column ->
                    val index = row * PLANTER_SIDE + column
                    val isCentre = index == PLANTER_CENTRE
                    val position = if (isCentre) -1 else DonorCells.indexOf(index)
                    // The middle plant keeps every slot the donors cannot take
                    // off it, so which one goes there is part of the plan and
                    // gets named like any donor.
                    val genome = if (isCentre) step.centre else donors.getOrNull(position)
                    PlanterCell(
                        genome = genome,
                        isCentre = isCentre,
                        // `position` is -1 for the middle, which is not part of
                        // the order — it goes in first and separately. Without
                        // the guard `takeIf` keeps `-1 + 1`, and a badge reading
                        // "0" on the middle plant is an instruction, not a
                        // rendering artefact.
                        sequence = (position + 1).takeIf {
                            !isCentre && genome != null &&
                                order != null && position < order.decisive
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanterCell(
    genome: Genome?,
    isCentre: Boolean,
    sequence: Int?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val centreLabel = stringResource(SharedRes.strings.put_in_centre)
    val emptyLabel = stringResource(SharedRes.strings.none)
    // Reached by a step that names no middle plant: the donors settle every slot
    // on their own, so any spare will do. A highlighted centre left blank would
    // read as "the plan forgot one", which is why the cell says so in words.
    val anyPlantLabel = stringResource(SharedRes.strings.centre_any_plant)
    val spelled = genome?.genes?.joinToString(" ") { it.symbol.toString() }
    val orderLabel = sequence?.let { stringResource(SharedRes.strings.plant_nth, it) }
    val description = when {
        spelled != null && isCentre -> "$centreLabel: $spelled"
        // The order is the point of the number, so it leads — a screen reader
        // hearing the genome first would have to hold six letters to find out
        // when to plant them.
        spelled != null && orderLabel != null -> "$orderLabel: $spelled"
        spelled != null -> spelled
        isCentre -> "$centreLabel: $anyPlantLabel"
        else -> emptyLabel
    }
    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .clearAndSetSemantics { contentDescription = description },
        shape = MaterialTheme.shapes.extraSmall,
        color = when {
            genome == null && !isCentre -> Color.Transparent
            isCentre -> scheme.surfaceContainerHighest
            else -> scheme.surfaceContainerLow
        },
        contentColor = scheme.onSurface,
        border = BorderStroke(
            width = if (isCentre) PlanterCentreBorder else PlanterCellBorder,
            color = if (isCentre) scheme.primary else scheme.outlineVariant,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                genome != null -> CompactGenome(genome = genome)
                isCentre -> Text(
                    text = anyPlantLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = spacing.xxsmall),
                )
            }
            if (sequence != null && genome != null) {
                PlantingOrderBadge(
                    sequence = sequence,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
        }
    }
}

/**
 * The position a donor goes in, when order decides how a tie lands.
 *
 * Sits in the corner of the cell rather than beside the letters: it is not part
 * of the genome, and a player scanning the grid for "what do I plant first"
 * should find four numbers rather than four six-letter strings with a digit in
 * them. The cell already carries the whole thing as one label for screen
 * readers, so this is decorative.
 */
@Composable
private fun PlantingOrderBadge(sequence: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.padding(spacing.xxsmall),
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Text(
            text = sequence.toString(),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = PlanterBadgePadding),
        )
    }
}

/** Six letters over two lines — a full [GeneStringRow] never fits a ninth of a planter. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CompactGenome(genome: Genome) {
    val badColor = MaterialTheme.colorScheme.error
    val text = remember(genome, badColor) {
        buildAnnotatedString {
            genome.genes.forEachIndexed { index, gene ->
                if (index == GENE_LINE_LENGTH) append('\n')
                if (gene.isBeneficial) {
                    append(gene.symbol)
                } else {
                    withStyle(SpanStyle(color = badColor)) { append(gene.symbol) }
                }
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMediumEmphasized,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(spacing.xxsmall),
    )
}

@Composable
private fun PlanterGridPreview() {
    val donor = Genome.of(
        Gene.GROWTH,
        Gene.GROWTH,
        Gene.YIELD,
        Gene.YIELD,
        Gene.HARDINESS,
        Gene.WATER,
    )
    val centre = Genome.of(
        Gene.GROWTH,
        Gene.YIELD,
        Gene.GROWTH,
        Gene.YIELD,
        Gene.WATER,
        Gene.HARDINESS,
    )
    val other = Genome.of(
        Gene.YIELD,
        Gene.YIELD,
        Gene.GROWTH,
        Gene.HARDINESS,
        Gene.GROWTH,
        Gene.HARDINESS,
    )
    RustHubTheme {
        PlanterGrid(
            step = BreedingStep(
                index = 0,
                donors = persistentListOf(DonorPlacement(donor, 2), DonorPlacement(other, 2)),
                outcome = PredictedGenome(
                    List(Gene.SLOTS) { GeneOutcome.of(Gene.GROWTH) }.toImmutableList()
                ),
                result = null,
                centre = centre,
                // Two distinct donors and a genome that lands on target — the
                // shape that actually shows badges, so the preview exercises
                // them, and a `decisive` short of the donor count so it also
                // exercises the unnumbered tail.
                plantingOrder = PlantingOrder(
                    plants = (List(2) { donor } + List(2) { other }).toImmutableList(),
                    result = donor,
                    landsOnPlan = true,
                    decisive = 2,
                ),
            ),
            modifier = Modifier.width(220.dp),
        )
    }
}

/** The other shape a step takes: donors that settle every slot, so the middle is free. */
@Composable
private fun PlanterGridAnyCentrePreview() {
    val donor = Genome.of(
        Gene.GROWTH,
        Gene.GROWTH,
        Gene.YIELD,
        Gene.YIELD,
        Gene.HARDINESS,
        Gene.HARDINESS,
    )
    RustHubTheme {
        PlanterGrid(
            step = BreedingStep(
                index = 0,
                donors = persistentListOf(DonorPlacement(donor, 2)),
                outcome = PredictedGenome(
                    List(Gene.SLOTS) { GeneOutcome.of(Gene.GROWTH) }.toImmutableList()
                ),
                result = null,
                centre = null,
            ),
            modifier = Modifier.width(220.dp),
        )
    }
}
