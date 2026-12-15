package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.max

/** Port of the game's `PressurePad` (docs/electricity-planner.md §7.23). */
class PressurePad(spec: EntitySpec) : BaseDetector(spec) {

    private val pressPowerTime = rule(RuleKeys.PAD_PRESS_POWER_SECONDS)
    private val pressPowerAmount = rule(RuleKeys.PAD_PRESS_POWER_AMOUNT).toInt()

    /** `Flag_EmittingPower`. */
    private var emitting = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as PressurePad
        emitting = source.emitting
    }

    override fun consumptionAmount(): Int = 0

    override fun isRootEntity(): Boolean = true

    override fun shouldTrigger(): Boolean = true

    override fun onDetectorTriggered() {
        host.invoke(this, UNPOWER_TIME, pressPowerTime)
        emitting = true
    }

    override fun onDetectorReleased() {
        emitting = false
    }

    /** At least the burst while emitting, then the input while powered. */
    override fun getPassthroughAmount(outputSlot: Int): Int {
        if (!hasContents) return 0
        val passthrough = super.getPassthroughAmount(outputSlot)
        return when {
            emitting -> max(pressPowerAmount, passthrough)
            hasPower -> passthrough
            else -> 0
        }
    }

    override fun onInvoke(method: String) {
        if (method == UNPOWER_TIME) unpowerTime() else super.onInvoke(method)
    }

    /** `UnpowerTime`. */
    private fun unpowerTime() {
        emitting = false
        markDirty()
    }

    private companion object {
        const val UNPOWER_TIME = "UnpowerTime"
    }
}
