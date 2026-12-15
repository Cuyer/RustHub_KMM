package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.math.max

/** Port of the game's `PressButton`, as a deployed button (docs/electricity-planner.md §7.21). */
class PressButton(spec: EntitySpec) : IoEntity(spec) {

    private val pressDuration = rule(RuleKeys.BUTTON_PRESS_DURATION_SECONDS)
    private val pressPowerTime = rule(RuleKeys.BUTTON_PRESS_POWER_SECONDS)
    private val pressPowerAmount = rule(RuleKeys.BUTTON_PRESS_POWER_AMOUNT).toInt()

    /** `Flag_EmittingPower`. */
    private var emitting = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as PressButton
        emitting = source.emitting
    }

    override fun consumptionAmount(): Int = 0

    /** A deployed button has a `sourceItem`, so it passes power only while emitting. */
    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (isOn && emitting) max(pressPowerAmount, super.getPassthroughAmount(0)) else 0

    override val playerAction: PlayerActionKind get() = PlayerActionKind.PRESS

    override fun onPlayerAction(action: PlayerAction) {
        if (action is PlayerAction.Press) press()
    }

    override fun onInvoke(method: String) {
        when (method) {
            UNPOWER_TIME -> unpowerTime()
            UNPRESS -> unpress()
            else -> super.onInvoke(method)
        }
    }

    /** `Press`: ignored while the button is down. */
    private fun press() {
        if (isOn) return
        isOn = true
        emitting = true
        host.invoke(this, UNPOWER_TIME, pressPowerTime)
        markDirty()
        host.invoke(this, UNPRESS, pressDuration)
        host.emit(this, TRIGGERED)
    }

    /** `UnpowerTime`. */
    private fun unpowerTime() {
        emitting = false
        markDirty()
    }

    /** `Unpress`. */
    private fun unpress() {
        isOn = false
        markDirty()
        host.emit(this, RELEASED)
    }

    private companion object {
        const val UNPOWER_TIME = "UnpowerTime"
        const val UNPRESS = "Unpress"
    }
}
