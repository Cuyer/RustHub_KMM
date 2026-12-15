package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max

/** Port of the game's `PowerCounter` (docs/electricity-planner.md §7.15). */
class PowerCounter(spec: EntitySpec) : IoEntity(spec) {

    private val maximum = rule(RuleKeys.COUNTER_MAXIMUM).toInt()
    private val resetTarget = rule(RuleKeys.COUNTER_RESET_TARGET).toInt()

    /** `targetCounterNumber`: the setting, clamped as `SERVER_SetTarget` clamps it. */
    private val target: Int = spec.element.settings.counterTarget
        ?.let { clamp(it, rule(RuleKeys.COUNTER_MINIMUM_TARGET).toInt(), maximum) }
        ?: rule(RuleKeys.COUNTER_DEFAULT_TARGET).toInt()

    /** `counterNumber`. */
    var counterNumber: Int = 0
        private set

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as PowerCounter
        counterNumber = source.counterNumber
    }

    override val logsPower: Boolean get() = false

    override fun consumptionAmount(): Int = 0

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (counterNumber >= target) super.getPassthroughAmount(outputSlot) else 0

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == 0 && counterNumber >= target

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 0) super.updateHasPower(inputAmount, inputSlot)
    }

    /** Counts any update above 0 on the three counter inputs; Power In goes the usual way. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        if (inputAmount > 0 && inputSlot != 0) {
            val before = counterNumber
            when (inputSlot) {
                1 -> counterNumber++
                2 -> counterNumber = max(counterNumber - 1, 0)
                3 -> counterNumber = resetTarget
            }
            counterNumber = clamp(counterNumber, 0, maximum)
            if (before != counterNumber) markDirty()
        }
        if (inputSlot == 0) super.updateFromInput(inputAmount, inputSlot)
    }

    /** The number on the display. */
    override fun stored(): Int = counterNumber
}
