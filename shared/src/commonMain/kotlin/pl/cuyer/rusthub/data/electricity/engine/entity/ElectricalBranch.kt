package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import kotlin.math.min

/** Port of the game's `ElectricalBranch` (docs/electricity-planner.md §7.7). */
class ElectricalBranch(spec: EntitySpec) : IoEntity(spec) {

    /** `branchAmount`: the setting, clamped as `SetBranchOffPower` clamps it, else the default. */
    private val branchAmount: Int = spec.element.settings.branchAmount
        ?.let {
            clamp(
                it,
                rule(RuleKeys.BRANCH_MINIMUM_AMOUNT).toInt(),
                rule(RuleKeys.BRANCH_MAXIMUM_AMOUNT).toInt(),
            )
        }
        ?: rule(RuleKeys.BRANCH_DEFAULT_AMOUNT).toInt()

    override fun consumptionAmount(): Int = 0

    /** Output 0 gets what is left after the branch amount; output 1 gets up to the amount. */
    override fun getPassthroughAmount(outputSlot: Int): Int {
        val energy = getCurrentEnergy()
        return when (outputSlot) {
            0 -> clamp(energy - branchAmount, 0, energy)
            1 -> min(energy, branchAmount)
            else -> 0
        }
    }
}
