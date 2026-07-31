package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * One slot as read from the camera.
 *
 * [isBeneficial] comes from the box's fill colour, which is far more reliable
 * than the letter — so a slot can be known-good-but-unread ([gene] null), and
 * the UI can still show something useful while asking the player to confirm.
 */
@Immutable
data class ScannedSlot(
    val gene: Gene?,
    val confidence: Float,
    val isBeneficial: Boolean,
) {
    val isConfident: Boolean get() = gene != null && confidence >= CONFIDENT_THRESHOLD

    companion object {
        /** Below this a slot is flagged for the player to check. */
        const val CONFIDENT_THRESHOLD = 0.7f
    }
}

/**
 * A whole read of the six-slot row.
 *
 * This is a *proposal*, never a commitment: a misread gene silently produces a
 * wrong breeding plan, which is far worse than asking the player to glance at
 * six letters. Nothing in the app writes a scan straight into the library.
 */
@Immutable
data class GeneScanResult(
    val slots: ImmutableList<ScannedSlot>,
) {
    init {
        require(slots.size == Gene.SLOTS) {
            "A scan covers exactly ${Gene.SLOTS} slots, got ${slots.size}"
        }
    }

    /** Non-null only when every slot was read. */
    val genome: Genome?
        get() = slots.map { it.gene ?: return null }.toImmutableList().let(::Genome)

    val isComplete: Boolean get() = slots.all { it.gene != null }

    /** True when any slot is unread or read weakly — drives the "check this" hint. */
    val needsReview: Boolean get() = slots.any { !it.isConfident }

    companion object {
        fun of(slots: List<ScannedSlot>): GeneScanResult =
            GeneScanResult(slots.toImmutableList())
    }
}
