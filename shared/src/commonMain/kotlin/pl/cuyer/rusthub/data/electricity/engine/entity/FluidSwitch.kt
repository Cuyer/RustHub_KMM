package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * Port of the game's `FluidSwitch` (docs/electricity-planner.md §7.38): an [ElectricSwitch] on
 * water. Toggle and Pump Power are electric inputs on a water entity, so they reach only
 * [ioStateChanged].
 */
class FluidSwitch(spec: EntitySpec) : ElectricSwitch(spec) {

    private val sendChangedSeconds = rule(RuleKeys.RESPONSE_TIME_SECONDS) *
        rule(RuleKeys.FLUID_SWITCH_SEND_CHANGED_RESPONSE_TIMES)
    private var pumpEnabled = false
    private var lastToggleInput = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as FluidSwitch
        pumpEnabled = source.pumpEnabled
        lastToggleInput = source.lastToggleInput
    }

    /** Replaces the base's, so the switch counts no flicker. */
    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == TOGGLE && lastToggleInput != inputAmount) {
            lastToggleInput = inputAmount
            setSwitch(inputAmount > 0)
        }
        if (inputSlot != PUMP_POWER) return
        val wasEnabled = pumpEnabled
        pumpEnabled = inputAmount > 0
        if (wasEnabled != pumpEnabled) {
            lastPassthroughEnergy = -1
            sendChangedToRoot(forceUpdate = true)
        }
    }

    /** `SetSwitch`, then `DelayedSendChanged` so the containers above walk their drains. */
    override fun setSwitch(state: Boolean) {
        super.setSwitch(state)
        host.invoke(this, DELAYED_SEND_CHANGED, sendChangedSeconds)
    }

    override fun allowLiquidPassthrough(fromSource: IoEntity): Boolean =
        isOn && super.allowLiquidPassthrough(fromSource)

    override fun onInvoke(method: String) {
        when (method) {
            DELAYED_SEND_CHANGED -> sendChangedToRoot(forceUpdate = true)
            else -> super.onInvoke(method)
        }
    }

    private companion object {
        const val TOGGLE = 1
        const val PUMP_POWER = 2
        const val DELAYED_SEND_CHANGED = "DelayedSendChanged"
    }
}
