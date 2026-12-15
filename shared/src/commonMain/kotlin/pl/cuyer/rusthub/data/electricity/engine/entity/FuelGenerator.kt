package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType

/** Port of `FuelGenerator` (§7.3), never short of fuel. */
class FuelGenerator(spec: EntitySpec) : IoEntity(spec) {
    override val logsPower: Boolean get() = false

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    /** `outputEnergy`. */
    override fun maximalPowerOutput(): Int = spec.component.generation ?: 0

    /** `Init`: a generator saved running starts running. */
    override fun onStart() {
        if (!spec.element.settings.switchedOn) return
        isOn = true
        currentEnergy = calculateCurrentEnergy(0, 0)
    }

    /** Power into slot 0 (Force Start) turns it on, into slot 1 (Force Stop) off. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 0 && inputAmount > 0) turnOn()
        if (inputSlot == 1 && inputAmount > 0) turnOff()
        super.updateFromInput(inputAmount, inputSlot)
    }

    override fun calculateCurrentEnergy(inputAmount: Int, inputSlot: Int): Int =
        if (isOn) maximalPowerOutput() else 0

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0) currentEnergy else 0

    override fun allowDrainFrom(outputSlot: Int): Boolean = false

    /** `RPC_EngineSwitch`. */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        if (isOn) turnOff() else turnOn()
    }

    private fun turnOn() {
        if (isOn) return
        isOn = true
        currentEnergy = calculateCurrentEnergy(0, 0)
        markDirty()
        host.emit(this, SimulationEventType.SWITCHED_ON)
    }

    private fun turnOff() {
        if (!isOn) return
        isOn = false
        currentEnergy = calculateCurrentEnergy(0, 0)
        markDirty()
        host.emit(this, SimulationEventType.SWITCHED_OFF)
    }
}
