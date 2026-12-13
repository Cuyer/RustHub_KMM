package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.RfObject
import pl.cuyer.rusthub.data.electricity.engine.RfRegistry
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/** Port of the game's `RFReceiver` (docs/electricity-planner.md §7.28). */
class RFReceiver(spec: EntitySpec) : IoEntity(spec), RfObject {

    private val frequency = RfRegistry.clampFrequency(
        spec.element.settings.rfFrequency ?: rule(RuleKeys.RF_RECEIVER_FREQUENCY).toInt(),
        spec.rules,
    )

    override fun wantsPower(inputIndex: Int): Boolean = isOn

    override fun getPassthroughAmount(outputSlot: Int): Int = if (isOn) getCurrentEnergy() else 0

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        super.updateFromInput(inputAmount, inputSlot)
        if (inputAmount > 0 && !isOn) {
            host.rf.listen(frequency, this)
        } else if (inputAmount == 0) {
            host.rf.unlisten(frequency, this)
            isOn = false
        }
    }

    /** `RFSignalUpdate`: never turns an unpowered receiver on. */
    override fun rfSignalUpdate(on: Boolean) {
        if (isOn == on || (on && !hasPower)) return
        isOn = on
        markDirty()
    }
}
