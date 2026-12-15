package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap

/** Port of the game's `ElectricalBlocker` (docs/electricity-planner.md §7.9). */
open class ElectricalBlocker(spec: EntitySpec) : IoEntity(spec) {

    /** `input1Amount`: what reaches Block Passthrough (slot 1). */
    protected var blockAmount: Int = 0

    /** `input2Amount`: what reaches Power In (slot 0). */
    protected var powerAmount: Int = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as ElectricalBlocker
        blockAmount = source.blockAmount
        powerAmount = source.powerAmount
    }

    override fun consumptionAmount(): Int = 0

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (isOn) 0 else super.getPassthroughAmount(outputSlot)

    override fun wantsPower(inputIndex: Int): Boolean =
        if (inputIndex != 0 || !isFlickering()) !isOn else true

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        hasPower = powerAmount > 0
    }

    /** `UpdateBlocked`: on while the block input has power; a change re-sends the output. */
    protected open fun updateBlocked() {
        val wasOn = isOn
        isOn = blockAmount > 0
        if (wasOn != isOn) markDirty()
    }

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        when (inputSlot) {
            1 -> {
                blockAmount = inputAmount
                updateBlocked()
            }
            0 -> {
                powerAmount = inputAmount
                super.updateFromInput(inputAmount, inputSlot)
            }
        }
    }
}
