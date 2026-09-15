package pl.cuyer.rusthub.presentation.features.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.data.farming.SolverProgress
import pl.cuyer.rusthub.domain.model.farming.BreedingPlan
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.ParsedGeneStrings

/**
 * [draft] is the slot-by-slot gene picker and [rawInput] the paste-a-gene-string
 * field. They are independent inputs onto the same library, so a half-filled
 * draft never blocks pasting and neither clears the other.
 *
 * [input] is [rawInput] already read, kept in state so the field can say how
 * many gene strings it found without the screen parsing the text a second time.
 */
@Immutable
data class FarmingState(
    val clones: ImmutableList<CloneEntry> = persistentListOf(),
    val draft: ImmutableList<Gene?> = persistentListOf(null, null, null, null, null, null),
    val rawInput: String = "",
    val input: ParsedGeneStrings = ParsedGeneStrings(),
    val inputError: Boolean = false,
    val target: GeneTarget = GeneTarget.Temperate,
    /**
     * Desired genes no clone in the library carries. Crossbreeding redistributes
     * genes rather than creating them, so while this is non-empty the target
     * cannot be reached by any arrangement of planters.
     */
    val missingGenes: ImmutableList<Gene> = persistentListOf(),
    val isSolving: Boolean = false,
    val progress: SolverProgress? = null,
    val plan: BreedingPlan? = null,
    /**
     * New for every plan put on screen. The plan's own id is derived from what
     * was solved, so calculating the same library again gives the same id; this
     * tells the two reveals apart for the result interstitial's solve count.
     */
    val planRevealId: Long? = null,
    val isLoading: Boolean = true,
) {

    /**
     * Where the next named gene goes: the first empty slot, else past the end.
     *
     * The single definition of the draft's cursor. Both the view model's entry
     * and backspace handlers and the screen's enablement read it here, so a
     * disabled key can never disagree with what pressing it would have done.
     */
    val draftCursor: Int
        get() = draft.indexOfFirst { it == null }.takeIf { it >= 0 } ?: draft.size

    /** Whether the gene pad has a slot left to write into. */
    val canEnterGene: Boolean get() = draftCursor < Gene.SLOTS

    /** Whether backspace has a slot to clear — none when the cursor is at the start. */
    val canBackspace: Boolean get() = draftCursor > 0

    /** The solver needs something to breed from. */
    val canCalculate: Boolean get() = clones.isNotEmpty()

    /**
     * Whether to warn that the target asks for a gene nobody carries. Held back
     * until there is a library, since an empty one is missing everything and
     * that is not news.
     */
    val showsMissingGenes: Boolean get() = missingGenes.isNotEmpty() && clones.isNotEmpty()

    /** Whether the paste field holds at least one readable gene string. */
    val canAddInput: Boolean get() = input.genomes.isNotEmpty()

    /** Whether the paste field holds a list rather than one gene string. */
    val inputHoldsList: Boolean get() = input.genomes.size > 1
}
