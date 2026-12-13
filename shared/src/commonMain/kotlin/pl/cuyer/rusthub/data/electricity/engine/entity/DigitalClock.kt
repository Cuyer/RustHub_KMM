package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity

/**
 * Port of the game's `DigitalClock` without alarms, which a plan cannot set: lit while powered,
 * never ringing, so it passes nothing (docs/electricity-planner.md §7.18).
 */
class DigitalClock(spec: EntitySpec) : IoEntity(spec) {

    override val logsPower: Boolean get() = false

    override fun getPassthroughAmount(outputSlot: Int): Int = 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        isOn = hasPower
    }
}
