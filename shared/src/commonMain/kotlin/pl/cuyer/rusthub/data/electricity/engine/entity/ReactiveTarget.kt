package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED

/**
 * Port of the game's `ReactiveTarget` (docs/electricity-planner.md §7.29), the paintable one
 * included. `On` is upright; a `Press` is a hit that knocks it down.
 */
class ReactiveTarget(spec: EntitySpec) : IoEntity(spec) {

    private val fps = rule(RuleKeys.FRAMES_PER_SECOND)
    private val activationPowerTime = rule(RuleKeys.TARGET_ACTIVATION_POWER_SECONDS)
    private val activationPowerAmount = rule(RuleKeys.TARGET_ACTIVATION_POWER_AMOUNT).toInt()

    /** `Flag_KnockedDown`. */
    private var knockedDown = false
    private var lastToggleFrame = Long.MIN_VALUE / 2
    private var inputAmountReset = 0
    private var inputAmountLower = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as ReactiveTarget
        knockedDown = source.knockedDown
        lastToggleFrame = source.lastToggleFrame
        inputAmountReset = source.inputAmountReset
        inputAmountLower = source.inputAmountLower
    }

    private val isLowered: Boolean get() = !isOn
    private val isKnockedDown: Boolean get() = isLowered && knockedDown

    /** A target starts upright. */
    override fun onStart() {
        isOn = true
    }

    override fun isRootEntity(): Boolean = true

    override fun getPassthroughAmount(outputSlot: Int): Int = when {
        !isLowered -> 0
        hasPower -> super.getPassthroughAmount(0)
        isKnockedDown && secondsSinceToggle() < activationPowerTime -> activationPowerAmount
        else -> 0
    }

    /** Reset and Lower move the target; only Power In reaches the `IOEntity` update. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        when (inputSlot) {
            0 -> super.updateFromInput(inputAmount, inputSlot)
            1 -> {
                inputAmountReset = inputAmount
                if (inputAmount > 0) resetTarget()
            }
            2 -> {
                inputAmountLower = inputAmount
                if (inputAmount > 0) lowerTarget()
            }
        }
    }

    /** A hit that empties `knockdownHealth` (`OnHitShared`): only an upright target falls. */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.PRESS

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Press || isLowered) return
        isOn = false
        knockedDown = true
        host.emit(this, TRIGGERED)
        queueReset()
        sendPowerBurst()
    }

    override fun onInvoke(method: String) {
        if (method == RESET_TARGET) resetTarget() else super.onInvoke(method)
    }

    private fun secondsSinceToggle(): Double = (host.frame - lastToggleFrame) / fps

    /** `CanToggle`. */
    private fun canToggle(): Boolean {
        val cooldown = if (inputAmountReset > 0) {
            RuleKeys.TARGET_TOGGLE_COOLDOWN_WITH_INPUT_SECONDS
        } else {
            RuleKeys.TARGET_TOGGLE_COOLDOWN_SECONDS
        }
        return secondsSinceToggle() > rule(cooldown)
    }

    /** `CanLower`: the stronger of the two inputs wins. */
    private fun canLower(): Boolean =
        if (inputAmountLower <= inputAmountReset) inputAmountReset == 0 else true

    /** `CanReset`. */
    private fun canReset(): Boolean =
        if (inputAmountReset <= inputAmountLower) inputAmountLower == 0 else true

    /** `QueueReset`. */
    private fun queueReset() {
        val delay = if (inputAmountReset > 0) {
            RuleKeys.TARGET_RESET_WITH_INPUT_SECONDS
        } else {
            RuleKeys.TARGET_RESET_SECONDS
        }
        host.invoke(this, RESET_TARGET, rule(delay))
    }

    /** `ResetTarget`: stands a lowered target up. */
    private fun resetTarget() {
        if (!isLowered || !canToggle() || !canReset()) return
        host.cancelInvoke(this, RESET_TARGET)
        if (knockedDown) host.emit(this, RELEASED)
        isOn = true
        knockedDown = false
        sendPowerBurst()
    }

    /** `LowerTarget`. */
    private fun lowerTarget() {
        if (isKnockedDown || !canToggle() || !canLower()) return
        isOn = false
        sendPowerBurst()
    }

    /** `SendPowerBurst`: re-sends now and once the activation burst is over. */
    private fun sendPowerBurst() {
        lastToggleFrame = host.frame
        markDirtyForceUpdateOutputs()
        val refresh = activationPowerTime * rule(RuleKeys.TARGET_BURST_REFRESH_FACTOR)
        host.invoke(this, IoEntity.MARK_DIRTY_FORCE_UPDATE_OUTPUTS, refresh)
    }

    private companion object {
        const val RESET_TARGET = "ResetTarget"
    }
}
