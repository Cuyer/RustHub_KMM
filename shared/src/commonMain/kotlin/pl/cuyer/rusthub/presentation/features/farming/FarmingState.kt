package pl.cuyer.rusthub.presentation.features.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.data.farming.SolverProgress
import pl.cuyer.rusthub.domain.model.farming.BreedingPlan
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget

/**
 * [draft] is the slot-by-slot gene picker and [rawInput] the paste-a-gene-string
 * field. They are independent inputs onto the same library, so a half-filled
 * draft never blocks pasting and neither clears the other.
 */
@Immutable
data class FarmingState(
    val clones: ImmutableList<CloneEntry> = persistentListOf(),
    val draft: ImmutableList<Gene?> = persistentListOf(null, null, null, null, null, null),
    val rawInput: String = "",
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
    val isLoading: Boolean = true,
)
