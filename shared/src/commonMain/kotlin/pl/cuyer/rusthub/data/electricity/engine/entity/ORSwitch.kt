package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max

/** Port of the game's `ORSwitch` (docs/electricity-planner.md §7.12). */
class ORSwitch(spec: EntitySpec) : TwoInputGate(spec) {

    private val searchDepth = rule(RuleKeys.BACKTRACKING).toInt()

    override fun wantsPower(inputIndex: Int): Boolean = when {
        isFlickering() -> true
        input1Amount == 0 && input2Amount == 0 -> false
        else -> isLargerInput(inputIndex)
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        max(0, max(input1Amount, input2Amount))

    /** An input whose wire leads back here is stored as 0. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        val amount = if (isConnectedTo(this, inputSlot, searchDepth, false)) 0 else inputAmount
        record(inputSlot, amount)
        isOn = input1Amount + input2Amount > 0
        super.updateFromInput(amount, inputSlot)
    }
}
