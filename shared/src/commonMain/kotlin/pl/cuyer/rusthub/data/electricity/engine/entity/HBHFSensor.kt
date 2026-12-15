package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.min

/**
 * Port of the game's `HBHFSensor` (docs/electricity-planner.md §7.25). A detection is one player
 * its filter includes; the recount's ±0.1 s jitter is left out.
 */
class HBHFSensor(spec: EntitySpec) : BaseDetector(spec) {

    private val recountSeconds = rule(RuleKeys.HBHF_RECOUNT_SECONDS)
    private val playersOnTap = rule(RuleKeys.HBHF_PLAYERS_ON_TAP).toInt()
    private var detectedPlayers = 0

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as HBHFSensor
        detectedPlayers = source.detectedPlayers
    }

    /** One rW per detected player. */
    override fun getPassthroughAmount(outputSlot: Int): Int =
        min(detectedPlayers, getCurrentEnergy())

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        if (inputAmount == 0) detectedPlayers = 0
    }

    override fun onObjects() {
        super.onObjects()
        updatePassthroughAmount()
        host.invokeRepeating(this, UPDATE_PASSTHROUGH_AMOUNT, 0.0, recountSeconds)
    }

    override fun onEmpty() {
        super.onEmpty()
        updatePassthroughAmount()
        host.cancelInvoke(this, UPDATE_PASSTHROUGH_AMOUNT)
    }

    override fun onInvoke(method: String) {
        when (method) {
            UPDATE_PASSTHROUGH_AMOUNT -> updatePassthroughAmount()
            else -> super.onInvoke(method)
        }
    }

    /** `UpdatePassthroughAmount`: recounts while powered; a change re-sends the output. */
    private fun updatePassthroughAmount() {
        if (!hasPower) return
        val before = detectedPlayers
        detectedPlayers = if (hasContents) playersOnTap else 0
        if (detectedPlayers != before) markDirty()
    }

    private companion object {
        const val UPDATE_PASSTHROUGH_AMOUNT = "UpdatePassthroughAmount"
    }
}
