package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable

/** Where a genome in the player's library came from. */
@Immutable
enum class CloneSource {
    /** Typed in slot by slot, or pasted as a gene string. */
    MANUAL,

    /** Read from the camera by the gene scanner. */
    SCANNED,

    /** Produced by a previous crossbreed step and saved back to the library. */
    BRED,
}

/**
 * One genome the player actually holds, plus how many copies of it they have.
 *
 * [quantity] matters: clones of a plant are genetically identical, so planting
 * two copies of the same genome doubles that gene's weight in a slot — which is
 * exactly how you overpower a `W`/`X`. The popular web calculators enumerate
 * distinct genomes only and therefore never suggest this; the solver here
 * searches multisets bounded by [quantity].
 */
@Immutable
data class CloneEntry(
    val id: String,
    val genome: Genome,
    val label: String? = null,
    val quantity: Int = 1,
    val source: CloneSource = CloneSource.MANUAL,
    val createdAt: Long = 0L,
) {
    init {
        require(quantity >= 1) { "A clone entry needs at least one copy, got $quantity" }
    }

    companion object {
        /**
         * Practical ceiling on copies of a single genome. A plant yields a
         * handful of clones and a planter only holds
         * [GeneticsRules.LARGE_PLANTER_SLOTS], so anything above the donor cap
         * cannot change a result.
         */
        const val MAX_QUANTITY = 9
    }
}
