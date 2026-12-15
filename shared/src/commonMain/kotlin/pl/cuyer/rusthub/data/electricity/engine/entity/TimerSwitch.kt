package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * Port of the game's `TimerSwitch`, as the Timer's `CustomTimerSwitch` uses it
 * (docs/electricity-planner.md §7.16).
 */
class TimerSwitch(spec: EntitySpec) : IoEntity(spec) {

    /**
     * `timerLength` in frames: the setting unclamped, as the game takes it (0 s or less ends
     * the timer in its first tick), else the default.
     */
    private val timerFrames: Double = (
        spec.element.settings.timerSeconds?.toDouble() ?: rule(RuleKeys.TIMER_DEFAULT_SECONDS)
        ) * rule(RuleKeys.FRAMES_PER_SECOND)

    private var startFrame = 0L
    private var input1Amount = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as TimerSwitch
        startFrame = source.startFrame
        input1Amount = source.input1Amount
    }

    override val logsPower: Boolean get() = false

    override fun consumptionAmount(): Int = 0

    override fun wantsPassthroughPower(): Boolean = hasPower && isOn

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (!hasPower || !isOn) 0 else super.getPassthroughAmount(outputSlot)

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 0) super.updateHasPower(inputAmount, inputSlot)
    }

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        when (inputSlot) {
            0 -> {
                super.updateFromInput(inputAmount, inputSlot)
                if (!hasPower && host.isInvoking(this, ADVANCE_TIME)) endTimer()
            }
            1 -> if (input1Amount != inputAmount) {
                if (inputAmount > 0) switchPressed()
                input1Amount = inputAmount
            }
        }
    }

    /** `SVSwitch`: a player presses the timer. */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.PRESS

    override fun onPlayerAction(action: PlayerAction) {
        if (action is PlayerAction.Press) switchPressed()
    }

    override fun onInvoke(method: String) {
        if (method == ADVANCE_TIME) advanceTime() else super.onInvoke(method)
    }

    /** `SwitchPressed`: starts the timer when it is off and powered. */
    private fun switchPressed() {
        if (isOn || !hasPower) return
        startFrame = host.frame
        host.invokeRepeating(this, ADVANCE_TIME, 0.0, rule(RuleKeys.TIMER_ADVANCE_SECONDS))
        isOn = true
        markDirty()
    }

    /** `AdvanceTime`: ends the timer once its length has passed. */
    private fun advanceTime() {
        if (host.frame - startFrame >= timerFrames - EPSILON) endTimer()
    }

    /** `EndTimer`. */
    private fun endTimer() {
        host.cancelInvoke(this, ADVANCE_TIME)
        isOn = false
        markDirty()
    }

    private companion object {
        const val ADVANCE_TIME = "AdvanceTime"
        const val EPSILON = 1e-9
    }
}
