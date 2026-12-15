package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.math.min

/**
 * Port of the game's `SamSite` IO (docs/electricity-planner.md §7.32). A plan's SAM site is
 * loaded; a `Toggle` puts a target in range or takes it away, seen while powered.
 */
class SamSite(spec: EntitySpec) : IoEntity(spec) {

    private var targetInRange = false
    private var hasTarget = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as SamSite
        targetInRange = source.targetInRange
        hasTarget = source.hasTarget
    }

    /** Has Target while it has one; the ammo outputs never; Passthrough the rest. */
    override fun getPassthroughAmount(outputSlot: Int): Int = when (outputSlot) {
        0 -> if (hasTarget) min(1, getCurrentEnergy()) else 0
        1, 2 -> 0
        else -> getCurrentEnergy()
    }

    /** Invert Mode flips what it shoots (`Flag_TargetMode`), not its power. */
    override fun updateFromInput(inputAmount: Int, inputSlot: Int) {
        if (inputSlot != 0) return
        super.updateFromInput(inputAmount, inputSlot)
        scan()
    }

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        targetInRange = !targetInRange
        scan()
    }

    /** The target scan, which runs only while powered. */
    private fun scan() {
        if (hasPower) setTarget(targetInRange)
    }

    /** `SetTarget`: a new target calls `MarkIODirty`. */
    private fun setTarget(target: Boolean) {
        if (target == hasTarget) return
        hasTarget = target
        lastPassthroughEnergy = -1
        markDirtyForceUpdateOutputs()
        host.emit(this, if (target) TRIGGERED else RELEASED)
    }
}
