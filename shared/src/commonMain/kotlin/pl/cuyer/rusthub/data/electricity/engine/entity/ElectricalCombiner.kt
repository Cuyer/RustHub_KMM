package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * Port of the game's `ElectricalCombiner`, the Root Combiner and the Fluid Combiner
 * (docs/electricity-planner.md §7.8, §7.37).
 */
class ElectricalCombiner(spec: EntitySpec) : IoEntity(spec) {

    private val inputAmounts = IntArray(inputs.size)
    private val searchDepth = rule(RuleKeys.BACKTRACKING).toInt() * 2

    /** `Reserved7`: the last input was cut because its wire leads back here. */
    var loopDetected: Boolean = false
        private set

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as ElectricalCombiner
        source.inputAmounts.copyInto(inputAmounts)
        loopDetected = source.loopDetected
    }

    override fun isRootEntity(): Boolean = true

    override fun consumptionAmount(): Int = 0

    /** Both root inputs count as main power inputs (§7.8). */
    override fun isMainPowerInput(inputSlot: Int): Boolean =
        inputs.getOrNull(inputSlot)?.kind == ioType

    override fun getPassthroughAmount(outputSlot: Int): Int = inputAmounts.sum()

    /** `UpdateHasPower`: only the first two inputs count, so water on input 3 alone is no power. */
    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        hasPower = inputAmounts.getOrElse(0) { 0 } > 0 || inputAmounts.getOrElse(1) { 0 } > 0
    }

    /**
     * Records the input, cut to 0 when its wire loops back here or when its source is not a root
     * entity (a wire the game refuses), and passes the sum on.
     */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        var amount = inputAmount
        loopDetected = amount > 0 && isConnectedTo(this, inputSlot, searchDepth, true)
        if (loopDetected) amount = 0
        if (!fedByRoot(inputSlot)) amount = 0
        inputAmounts[inputSlot] = amount
        super.updateFromInput(inputAmounts.sum(), inputSlot)
    }

    /** Whether the wire into [inputSlot] comes from a root entity, as the game requires. */
    fun fedByRoot(inputSlot: Int): Boolean =
        inputs.getOrNull(inputSlot)?.connectedTo?.isRootEntity() == true
}
