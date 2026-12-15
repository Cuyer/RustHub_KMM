package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max

/**
 * The Memory Cell: port of the game's `ElectricalDFlipFlop`
 * (docs/electricity-planner.md §7.14).
 */
class ElectricalDFlipFlop(spec: EntitySpec) : IoEntity(spec) {

    private var setAmount = 0
    private var resetAmount = 0
    private var toggleAmount = 0
    private val searchDepth = rule(RuleKeys.BACKTRACKING).toInt()

    /** `Reserved7`: both outputs lead back here, so every input counts as 0. */
    var shortCircuit: Boolean = false
        private set

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as ElectricalDFlipFlop
        setAmount = source.setAmount
        resetAmount = source.resetAmount
        toggleAmount = source.toggleAmount
        shortCircuit = source.shortCircuit
    }

    override val logsPower: Boolean get() = false

    override fun consumptionAmount(): Int = 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        if (inputSlot == 0) super.updateHasPower(inputAmount, inputSlot)
    }

    /** `GetDesiredState`: Set wins, then Reset, then Toggle flips; otherwise it holds. */
    private fun desiredState(): Boolean = when {
        setAmount > 0 -> true
        resetAmount > 0 -> false
        toggleAmount > 0 -> !isOn
        else -> isOn
    }

    /** `UpdateState`: only with power; a change re-sends both outputs. */
    private fun updateState() {
        if (!hasPower) return
        val wasOn = isOn
        isOn = desiredState()
        if (wasOn != isOn) markDirtyForceUpdateOutputs()
    }

    /** `DetectShortCircuit`: both outputs lead back here. */
    private fun detectShortCircuit(): Boolean =
        outputs.indices.count { outputsConnectedTo(this, searchDepth, false, it) } >= 2

    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        shortCircuit = detectShortCircuit()
        val amount = if (shortCircuit && inputAmount > 0) 0 else inputAmount
        var changed = false
        when (inputSlot) {
            1 -> {
                changed = amount != setAmount
                setAmount = amount
            }
            2 -> {
                changed = amount != resetAmount
                resetAmount = amount
            }
            3 -> {
                changed = amount != toggleAmount
                toggleAmount = amount
            }
            0 -> {
                super.updateFromInput(amount, inputSlot)
                updateState()
            }
        }
        if (changed) updateState()
    }

    /** Power In for slot −1, and for an output a battery may drain through. */
    override fun getPassthroughAmount(outputSlot: Int): Int {
        val result = max(0, currentEnergy)
        if (outputSlot == -1) return result
        return if (allowDrainFrom(outputSlot)) result else 0
    }

    /** Output while on, Inverted Output while off; never clears `ensureOutputsUpdated`. */
    override fun updateOutputs() {
        if (!shouldUpdateOutputs() || !ensureOutputsUpdated) return
        val amount = getPassthroughAmount(-1)
        sendOutput(0, if (isOn) amount else 0)
        sendOutput(1, if (isOn) 0 else amount)
    }

    override fun allowDrainFrom(outputSlot: Int): Boolean = when {
        outputSlot == -1 -> true
        isFlickering() -> true
        !isOn -> outputSlot == 1
        else -> outputSlot == 0
    }

    override fun wantsPower(inputIndex: Int): Boolean = inputIndex == 0
}
