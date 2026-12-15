package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED

/**
 * Port of the game's `BiofuelGenerator` IO (docs/electricity-planner.md §7.33). It holds food
 * and cooks while stirred; a `Toggle` raises or clears "needs stirring".
 */
class BiofuelGenerator(spec: EntitySpec) : IoEntity(spec) {

    /** `Flag_NeedsStir`: food in and not stirred, so not cooking. */
    private var needsStirring = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as BiofuelGenerator
        needsStirring = source.needsStirring
    }

    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0 && hasPower && needsStirring) 1 else 0

    /** `DesiredPower`: nothing unless cooking (`Flag_Cooking`). */
    override fun desiredPower(inputIndex: Int): Int =
        if (needsStirring) 0 else super.desiredPower(inputIndex)

    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        needsStirring = !needsStirring
        host.emit(this, if (needsStirring) TRIGGERED else RELEASED)
        markDirty()
    }
}
