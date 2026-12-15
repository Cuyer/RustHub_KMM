package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/** Port of the game's `LaserDetector` (docs/electricity-planner.md §7.24). */
class LaserDetector(spec: EntitySpec) : BaseDetector(spec) {

    private val checkSeconds = rule(RuleKeys.LASER_CHECK_SECONDS)

    /** `Flag_Triggered`: the beam sees something. */
    private var seesSomething = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as LaserDetector
        seesSomething = source.seesSomething
    }

    /** The whole input, consumption included. */
    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (seesSomething) currentEnergy else 0

    override fun updateHasPower(inputAmount: Int, inputSlot: Int) {
        super.updateHasPower(inputAmount, inputSlot)
        if (inputAmount == 0) seesSomething = false
        onFlagsChanged()
    }

    override fun onObjects() {
        super.onObjects()
        onFlagsChanged()
    }

    override fun onEmpty() {
        super.onEmpty()
        seesSomething = false
        markDirty()
        onFlagsChanged()
    }

    override fun onInvoke(method: String) {
        if (method == VISIBILITY_CHECK) visibilityCheck() else super.onInvoke(method)
    }

    /**
     * `OnFlagsChanged`: the check repeats while powered with contents. It starts when the two
     * meet; later flag changes only move its phase, so it is not restarted.
     */
    private fun onFlagsChanged() {
        if (!hasPower || !hasContents) {
            host.cancelInvoke(this, VISIBILITY_CHECK)
        } else if (!host.isInvoking(this, VISIBILITY_CHECK)) {
            host.invokeRepeating(this, VISIBILITY_CHECK, 0.0, checkSeconds)
        }
    }

    /** `VisibilityCheck`: whatever is in the trigger is in the beam. */
    private fun visibilityCheck() {
        seesSomething = hasContents
        markDirty()
    }

    private companion object {
        const val VISIBILITY_CHECK = "VisibilityCheck"
    }
}
