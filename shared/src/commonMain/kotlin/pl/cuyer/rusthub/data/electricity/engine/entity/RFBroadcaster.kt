package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.RfObject
import pl.cuyer.rusthub.data.electricity.engine.RfRegistry
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/** Port of the game's `RFBroadcaster` (docs/electricity-planner.md §7.27). */
class RFBroadcaster(spec: EntitySpec) : IoEntity(spec), RfObject {

    private val frequency = RfRegistry.clampFrequency(
        spec.element.settings.rfFrequency ?: rule(RuleKeys.RF_BROADCASTER_FREQUENCY).toInt(),
        spec.rules,
    )

    override fun wantsPower(inputIndex: Int): Boolean = true

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        super.updateFromInput(inputAmount, inputSlot)
        host.rf.setBroadcasting(frequency, this, on = inputAmount > 0)
    }

    /** A broadcaster does not listen. */
    override fun rfSignalUpdate(on: Boolean) {}
}
