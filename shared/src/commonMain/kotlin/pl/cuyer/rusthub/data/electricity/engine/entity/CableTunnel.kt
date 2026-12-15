package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import kotlin.math.min

/** Port of the game's `CableTunnel` (docs/electricity-planner.md §7.10). */
class CableTunnel(spec: EntitySpec) : IoEntity(spec) {

    /** `inputAmounts`: what each channel last recorded, written only by [ioStateChanged]. */
    private val inputAmounts = IntArray(min(inputs.size, outputs.size))

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as CableTunnel
        source.inputAmounts.copyInto(inputAmounts)
    }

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
        for (channel in inputAmounts.indices) sendOutput(channel, inputAmounts[channel])
    }
}
