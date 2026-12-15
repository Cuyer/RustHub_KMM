package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.math.min

/** Port of the game's `StorageMonitor` (docs/electricity-planner.md §7.30). */
class StorageMonitor(spec: EntitySpec) : IoEntity(spec) {

    private val resetSeconds = rule(RuleKeys.STORAGE_MONITOR_RESET_SECONDS)

    /** Power Out: 1 rW while on; Passthrough: the rest. */
    override fun getPassthroughAmount(outputSlot: Int): Int = when (outputSlot) {
        0 -> if (isOn) min(1, getCurrentEnergy()) else 0
        1 -> if (isOn) getCurrentEnergy() - 1 else getCurrentEnergy()
        else -> 0
    }

    /** A `Press` is a change in the watched container (`OnContainerChanged`). */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.PRESS

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Press || !hasPower) return
        host.invoke(this, RESET_SWITCH, resetSeconds)
        if (isOn) return
        isOn = true
        markDirty()
        host.emit(this, TRIGGERED)
    }

    override fun onInvoke(method: String) {
        if (method == RESET_SWITCH) resetSwitch() else super.onInvoke(method)
    }

    /** `ResetSwitch`. */
    private fun resetSwitch() {
        if (isOn) host.emit(this, RELEASED)
        isOn = false
        markDirty()
    }

    private companion object {
        const val RESET_SWITCH = "ResetSwitch"
    }
}
