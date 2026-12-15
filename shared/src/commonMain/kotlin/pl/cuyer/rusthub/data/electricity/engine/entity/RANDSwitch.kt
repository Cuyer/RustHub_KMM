package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap

/** Port of the game's `RANDSwitch` (docs/electricity-planner.md §7.17). */
class RANDSwitch(spec: EntitySpec) : ElectricalBlocker(spec) {

    private var rand = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as RANDSwitch
        rand = source.rand
    }

    override val logsPower: Boolean get() = false

    override fun getPassthroughAmount(outputSlot: Int): Int = if (isOn) getCurrentEnergy() else 0

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == 0 && isOn

    /** On by the last roll; `HasPower` follows Power In, as the blocker's `UpdateHasPower` sets. */
    override fun updateBlocked() {
        val wasOn = isOn
        isOn = rand
        updateHasPower(blockAmount + powerAmount, 1)
        if (wasOn != isOn) markDirty()
    }

    /** Set above 0 rolls `Random.Range(0, 2) == 1`; Reset above 0 turns it off. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 1 && inputAmount > 0) {
            blockAmount = inputAmount
            rand = host.random.nextInt(0, 2) == 1
            updateBlocked()
        }
        if (inputSlot == 2) {
            if (inputAmount > 0) {
                rand = false
                updateBlocked()
            }
        } else {
            super.updateFromInput(inputAmount, inputSlot)
        }
    }
}
