package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity

/**
 * Port of the game's `Splitter`, the Splitter and the Fluid Splitter
 * (docs/electricity-planner.md §7.6, §7.37).
 */
class Splitter(spec: EntitySpec) : IoEntity(spec) {

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    /** An even share for each connected output; the remainder goes one each to the first. */
    override fun getPassthroughAmount(outputSlot: Int): Int {
        if (outputs.getOrNull(outputSlot)?.connectedTo == null) return 0
        val used = if (cachedOutputsUsed == 0) 1 else cachedOutputsUsed
        val energy = getCurrentEnergy()
        val rank = outputs.take(outputSlot).count { it.connectedTo != null }
        return energy / used + if (rank < energy % used) 1 else 0
    }
}
