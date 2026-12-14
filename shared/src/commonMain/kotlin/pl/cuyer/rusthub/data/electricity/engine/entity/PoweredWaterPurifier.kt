package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * Port of the game's `PoweredWaterPurifier` (docs/electricity-planner.md §7.41): a purifier
 * without a furnace that converts every `ConvertInterval` while powered and holding water.
 */
class PoweredWaterPurifier(spec: EntitySpec) : WaterPurifier(spec) {

    private val convertInterval =
        rule(RuleKeys.item(spec.component.shortName, "ConvertInterval"))

    override val hasFurnace: Boolean get() = false
    override val canProcess: Boolean get() = hasPower

    /** Unlike other containers, a consumer of power. */
    override val logsPower: Boolean get() = true

    /** Electric, so its power flag follows Power In; Water In's signal only changes state. */
    override val ioType: IoKind get() = IoKind.ELECTRIC

    /** `OnFlagsChanged` on the power flag. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        val had = hasPower
        super.updateHasPower(inputAmount, inputSlot)
        if (hasPower == had) return
        if (hasPower) startConverting() else host.cancelInvoke(this, CONVERT_WATER)
    }

    /** `OnItemAddedOrRemoved`: water arriving while powered starts it, an empty slot stops it. */
    override fun onItemAddedOrRemoved(added: Boolean) {
        super.onItemAddedOrRemoved(added)
        if (!hasLiquidItem()) {
            host.cancelInvoke(this, CONVERT_WATER)
        } else if (hasPower) {
            startConverting()
        }
    }

    override fun onInvoke(method: String) {
        if (method == CONVERT_WATER) convertWater() else super.onInvoke(method)
    }

    private fun startConverting() {
        if (!host.isInvoking(this, CONVERT_WATER)) {
            host.invokeRepeating(this, CONVERT_WATER, convertInterval, convertInterval)
        }
    }

    /** `ConvertWater()`: an interval's worth while it holds water, dropping the fraction. */
    private fun convertWater() {
        if (!hasDirtyWater()) return
        convertWater(convertInterval)
        dirtyWaterProcssed = 0.0
    }

    private companion object {
        const val CONVERT_WATER = "ConvertWater"
    }
}
