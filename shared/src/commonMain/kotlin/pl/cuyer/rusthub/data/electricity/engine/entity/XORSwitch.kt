package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max

/** Port of the game's `XORSwitch` (docs/electricity-planner.md §7.13). */
class XORSwitch(spec: EntitySpec) : TwoInputGate(spec) {

    private val searchDepth = rule(RuleKeys.BACKTRACKING).toInt()
    private val flagsDelaySeconds = rule(RuleKeys.XOR_UPDATE_FLAGS_DELAY_SECONDS)
    private var firstRun = true

    /** `Reserved7`: the last input was cut because its wire leads back here. */
    var loopDetected: Boolean = false
        private set

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as XORSwitch
        firstRun = source.firstRun
        loopDetected = source.loopDetected
    }

    override fun wantsPower(inputIndex: Int): Boolean = (input1Amount > 0) != (input2Amount > 0)

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (input1Amount > 0 && input2Amount > 0) 0 else max(0, max(input1Amount, input2Amount))

    /** Cuts a looping input, stores it, and lights up at once or, the first time, 0.1 s later. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        var amount = inputAmount
        loopDetected = amount > 0 && isConnectedTo(this, inputSlot, searchDepth, false)
        if (loopDetected) amount = 0
        record(inputSlot, amount)
        if (firstRun) {
            if (!host.isInvoking(this, UPDATE_FLAGS_DELAYED)) {
                host.invoke(this, UPDATE_FLAGS_DELAYED, flagsDelaySeconds)
            }
        } else {
            updateFlags()
        }
        firstRun = false
        super.updateFromInput(amount, inputSlot)
    }

    override fun onInvoke(method: String) {
        if (method == UPDATE_FLAGS_DELAYED) updateFlags() else super.onInvoke(method)
    }

    /** `UpdateFlags`: lit while exactly one input has power. */
    private fun updateFlags() {
        isOn = (input1Amount <= 0 || input2Amount <= 0) && max(input1Amount, input2Amount) > 0
    }

    private companion object {
        const val UPDATE_FLAGS_DELAYED = "UpdateFlags_Delayed"
    }
}
