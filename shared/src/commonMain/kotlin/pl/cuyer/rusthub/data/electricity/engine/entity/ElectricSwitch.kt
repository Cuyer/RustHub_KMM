package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_OFF
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.SWITCHED_ON

/**
 * Port of the game's `ElectricSwitch` (docs/electricity-planner.md §7.19). The Smart Switch's IO
 * code is the same line for line (§7.20), so it builds as this too.
 */
open class ElectricSwitch(spec: EntitySpec) : IoEntity(spec) {

    override fun onStart() {
        isOn = spec.element.settings.switchedOn
    }

    override fun consumptionAmount(): Int = 0

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == 0 && isOn

    override fun getPassthroughAmount(outputSlot: Int): Int = if (isOn) getCurrentEnergy() else 0

    /** Switch On and Switch Off keep the energy that reached Power In. */
    override fun calculateCurrentEnergy(inputAmount: Int, inputSlot: Int): Int =
        if (inputSlot != 0) currentEnergy else super.calculateCurrentEnergy(inputAmount, inputSlot)

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 1 && inputAmount > 0) setSwitch(true)
        if (inputSlot == 2 && inputAmount > 0) setSwitch(false)
        if (inputSlot == 0) super.updateHasPower(inputAmount, inputSlot)
    }

    /** `Flip`: a player's press. */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action is PlayerAction.Toggle) setSwitch(!isOn)
    }

    /** `SetSwitch`. */
    protected open fun setSwitch(state: Boolean) {
        if (state == isOn) return
        isOn = state
        host.emit(this, if (state) SWITCHED_ON else SWITCHED_OFF)
        markDirty()
    }
}
