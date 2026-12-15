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
 * Port of the game's `SeismicSensor` (docs/electricity-planner.md §7.26). Shaking follows taps;
 * while it lasts impacts keep coming, so the level holds and `SetOff` waits for the last one.
 */
class SeismicSensor(spec: EntitySpec) : IoEntity(spec) {

    private val holdSeconds = rule(RuleKeys.SEISMIC_HOLD_SECONDS)
    private val levelOnTap = rule(RuleKeys.SEISMIC_LEVEL_ON_TAP).toInt()
    private var vibrationLevel = 0
    private var shaking = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as SeismicSensor
        vibrationLevel = source.vibrationLevel
        shaking = source.shaking
    }

    /** The level, which can exceed the input. */
    override fun getPassthroughAmount(outputSlot: Int): Int = if (hasPower) vibrationLevel else 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        if (inputAmount == 0) resetIoState()
    }

    /** Impacts reach only powered sensors (`FilterOutSensors`), so power back resumes it. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        super.updateFromInput(inputAmount, inputSlot)
        if (shaking && hasPower) setVibrationLevel(levelOnTap)
    }

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        shaking = !shaking
        host.emit(this, if (shaking) TRIGGERED else RELEASED)
        // An impact: the shaking's first, or its last.
        if (hasPower) setVibrationLevel(levelOnTap)
    }

    override fun onInvoke(method: String) {
        if (method == SET_OFF) setOff() else super.onInvoke(method)
    }

    /** `SetVibrationLevel`. While shaking, the next impact would re-arm `SetOff` anyway. */
    private fun setVibrationLevel(value: Int) {
        if (value > vibrationLevel) {
            vibrationLevel = value
            isOn = true
            markDirty()
        }
        host.cancelInvoke(this, SET_OFF)
        if (!shaking) host.invoke(this, SET_OFF, holdSeconds)
    }

    /** `SetOff`. */
    private fun setOff() {
        vibrationLevel = 0
        isOn = false
        markDirty()
    }

    /** `ResetIOState`. */
    private fun resetIoState() {
        vibrationLevel = 0
        isOn = false
    }

    private companion object {
        const val SET_OFF = "SetOff"
    }
}
