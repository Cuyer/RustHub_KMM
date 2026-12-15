package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap

/**
 * What the game's `ANDSwitch`, `ORSwitch` and `XORSwitch` each repeat: two stored inputs, no
 * consumption, powered while either input is (docs/electricity-planner.md §7.11–§7.13).
 */
abstract class TwoInputGate(spec: EntitySpec) : IoEntity(spec) {

    /** `input1Amount`: Input A. */
    protected var input1Amount: Int = 0

    /** `input2Amount`: Input B. */
    protected var input2Amount: Int = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as TwoInputGate
        input1Amount = source.input1Amount
        input2Amount = source.input2Amount
    }

    override val logsPower: Boolean get() = false

    override fun consumptionAmount(): Int = 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        hasPower = input1Amount > 0 || input2Amount > 0
    }

    /** Stores [amount] as Input A (slot 0) or Input B (slot 1). */
    protected fun record(inputSlot: Int, amount: Int) {
        when (inputSlot) {
            0 -> input1Amount = amount
            1 -> input2Amount = amount
        }
    }

    /** The larger input wants power, A when they are equal. */
    protected fun isLargerInput(inputIndex: Int): Boolean =
        if (input1Amount == input2Amount) {
            inputIndex == 0
        } else {
            inputIndex == if (input1Amount <= input2Amount) 1 else 0
        }
}
