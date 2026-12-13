package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import kotlin.math.min

/** Port of the game's `CableTunnel` (docs/electricity-planner.md §7.10). */
class CableTunnel(spec: EntitySpec) : IoEntity(spec) {

    /** `inputAmounts`: what each channel last recorded, written only by [ioStateChanged]. */
    private val inputAmounts = IntArray(min(inputs.size, outputs.size))

    override fun wantsPower(inputIndex: Int): Boolean = true

    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        if (inputSlot in inputAmounts.indices) {
            val previous = inputAmounts[inputSlot]
            inputAmounts[inputSlot] = inputAmount
            if (inputAmount != previous) ensureOutputsUpdated = true
        }
        super.ioStateChanged(inputAmount, inputSlot)
    }

    /** Sends each channel's recorded amount on, and never clears `ensureOutputsUpdated`. */
    override fun updateOutputs() {
        if (!shouldUpdateOutputs() || !ensureOutputsUpdated) return
        for (channel in inputAmounts.indices) {
            val slot = outputs[channel]
            val target = slot.connectedTo ?: continue
            slot.lastSent = inputAmounts[channel]
            target.updateFromInput(inputAmounts[channel], slot.connectedToSlot)
        }
    }
}
