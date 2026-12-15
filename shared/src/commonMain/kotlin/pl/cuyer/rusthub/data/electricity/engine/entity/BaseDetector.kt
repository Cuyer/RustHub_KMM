package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED

/**
 * Port of the game's `BaseDetector` (docs/electricity-planner.md §7.22). Presence follows taps:
 * a `Toggle` is something entering, the next one it leaving. Both are logged, powered or not.
 */
abstract class BaseDetector(spec: EntitySpec) : IoEntity(spec) {

    /** `Flag_HasContents`. */
    protected var hasContents: Boolean = false
        private set

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as BaseDetector
        hasContents = source.hasContents
    }

    /** `ShouldTrigger`. */
    protected open fun shouldTrigger(): Boolean = hasPower

    protected open fun onDetectorTriggered() {}

    protected open fun onDetectorReleased() {}

    /** `OnObjects`: something entered. */
    protected open fun onObjects() {
        hasContents = true
        host.emit(this, TRIGGERED)
        if (shouldTrigger()) {
            onDetectorTriggered()
            markDirty()
        }
    }

    /** `OnEmpty`: the last thing left. */
    protected open fun onEmpty() {
        hasContents = false
        host.emit(this, RELEASED)
        if (shouldTrigger()) {
            onDetectorReleased()
            markDirty()
        }
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (hasContents) super.getPassthroughAmount(0) else 0

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        if (hasContents) onEmpty() else onObjects()
    }
}
