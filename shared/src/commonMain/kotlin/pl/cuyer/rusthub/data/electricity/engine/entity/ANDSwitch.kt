package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import kotlin.math.max

/** Port of the game's `ANDSwitch` (docs/electricity-planner.md §7.11). */
class ANDSwitch(spec: EntitySpec) : TwoInputGate(spec) {

    override fun wantsPower(inputIndex: Int): Boolean =
        input1Amount != 0 && input2Amount != 0 && isLargerInput(inputIndex)

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (input1Amount <= 0 || input2Amount <= 0) 0 else max(input1Amount, input2Amount)

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        record(inputSlot, inputAmount)
        isOn = input1Amount > 0 && input2Amount > 0
        super.updateFromInput(inputAmount, inputSlot)
    }
}
