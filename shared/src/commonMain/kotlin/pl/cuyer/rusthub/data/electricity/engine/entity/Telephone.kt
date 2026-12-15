package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED

/**
 * Port of the game's `Telephone` IO (docs/electricity-planner.md §7.34). A `Toggle` starts a
 * call when powered and ends one.
 */
class Telephone(spec: EntitySpec) : IoEntity(spec) {

    /** Whether a call rings or runs (`CallState.Ringing` or `InProcess`). */
    private var inCall = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as Telephone
        inCall = source.inCall
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (inCall) super.getPassthroughAmount(outputSlot) else 0

    /** `RequirePower`: losing power hangs up. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        if (!hasPower && inCall) setInCall(false)
    }

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        if (inCall) setInCall(false) else if (hasPower) setInCall(true)
    }

    /** `SetPhoneState`: every change re-sends the outputs. */
    private fun setInCall(call: Boolean) {
        inCall = call
        host.emit(this, if (call) TRIGGERED else RELEASED)
        markDirtyForceUpdateOutputs()
    }
}
