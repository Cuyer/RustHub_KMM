package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.WaterSource

/**
 * Port of the game's `WaterPump` (docs/electricity-planner.md §7.39): a container that, while
 * powered, adds `AmountPerPump` of the water at its intake every `PumpInterval`. Without power
 * it still feeds and fills what is below it.
 */
class WaterPump(spec: EntitySpec) : LiquidContainer(spec) {

    private val pumpInterval = rule(RuleKeys.item(spec.component.shortName, "PumpInterval"))
    private val amountPerPump =
        rule(RuleKeys.item(spec.component.shortName, "AmountPerPump")).toInt()
    private val intakeWater = spec.element.settings.waterSource ?: WaterSource.FRESH

    override val isWaterSource: Boolean get() = true

    /** Unlike other containers, a consumer of power. */
    override val logsPower: Boolean get() = true

    /** `OnFlagsChanged` on the power flag: power starts the pumping, its loss stops it. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        val had = hasPower
        super.updateHasPower(inputAmount, inputSlot)
        if (hasPower == had) return
        if (hasPower) {
            if (!host.isInvoking(this, CREATE_WATER)) {
                host.invokeRepeating(this, CREATE_WATER, pumpInterval, pumpInterval)
            }
            markDirtyForceUpdateOutputs()
        } else {
            host.cancelInvoke(this, CREATE_WATER)
        }
    }

    /** `GetPassthroughAmount`: the water it holds, up to the output flow. */
    /** `AmountPerPump` every `PumpInterval` while powered and not full (doc §7.39). */
    override fun waterPerSecond(): Double =
        if (!hasPower || (hasLiquidItem() && amount >= maxStackSize)) {
            0.0
        } else {
            amountPerPump / pumpInterval
        }

    override fun getPassthroughAmount(outputSlot: Int): Int = getCurrentEnergy()

    /** `UpdateOutputs`: every update is forced. */
    override fun updateOutputs() {
        ensureOutputsUpdated = true
        super.updateOutputs()
    }

    override fun onInvoke(method: String) {
        if (method == CREATE_WATER) createWater() else super.onInvoke(method)
    }

    /** `CreateWater`: the intake's water unless full (`IsFull`), then `UpdateOnFlag`. */
    private fun createWater() {
        if (hasLiquidItem() && amount >= maxStackSize) return
        addItem(intakeWater, amountPerPump)
        isOn = amount > 0
    }

    private companion object {
        const val CREATE_WATER = "CreateWater"
    }
}
