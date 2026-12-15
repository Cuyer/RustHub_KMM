package pl.cuyer.rusthub.data.electricity.engine.entity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.PartMap
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.RELEASED
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType.TRIGGERED
import kotlin.math.min

/**
 * Port of the game's `AutoTurret` IO (docs/electricity-planner.md §7.31). A plan's turret is
 * loaded; a `Toggle` puts a target in range or takes it away.
 */
class AutoTurret(spec: EntitySpec) : IoEntity(spec) {

    private val startupSeconds = rule(RuleKeys.TURRET_STARTUP_SECONDS)
    private var booting = false
    private var targetInRange = false

    /** `HasTarget`. */
    private var hasTarget = false

    override fun copyStateFrom(source: IoEntity, parts: PartMap) {
        super.copyStateFrom(source, parts)
        source as AutoTurret
        booting = source.booting
        targetInRange = source.targetInRange
        hasTarget = source.hasTarget
    }

    /** Has Target while it has one; Low Ammo and No Ammo never, as it is loaded. */
    override fun getPassthroughAmount(outputSlot: Int): Int =
        if (outputSlot == 0 && hasTarget) min(1, getCurrentEnergy()) else 0

    override fun ioStateChanged(inputAmount: Int, inputSlot: Int) {
        super.ioStateChanged(inputAmount, inputSlot)
        if (hasPower && !isOn) {
            initiateStartup()
        } else if ((!hasPower && isOn) || booting) {
            initiateShutdown()
        }
    }

    /** The game's scan runs every 0.2 s while online; the planner sees the change at once. */
    override val playerAction: PlayerActionKind get() = PlayerActionKind.TOGGLE

    override fun onPlayerAction(action: PlayerAction) {
        if (action !is PlayerAction.Toggle) return
        targetInRange = !targetInRange
        if (isOn) setTarget(targetInRange)
    }

    override fun onInvoke(method: String) {
        if (method == SET_ONLINE) setIsOnline(true) else super.onInvoke(method)
    }

    /** `InitiateStartup`. */
    private fun initiateStartup() {
        if (isOn || booting) return
        host.invoke(this, SET_ONLINE, startupSeconds)
        booting = true
    }

    /** `InitiateShutdown`. */
    private fun initiateShutdown() {
        if (!isOn && !booting) return
        host.cancelInvoke(this, SET_ONLINE)
        booting = false
        setIsOnline(false)
    }

    /** `SetIsOnline`: offline drops the target; coming online picks up one in range. */
    private fun setIsOnline(online: Boolean) {
        if (online == isOn) return
        isOn = online
        booting = false
        setTarget(online && targetInRange)
    }

    /** `SetTarget`: a change re-sends the outputs when Has Target is wired. */
    private fun setTarget(target: Boolean) {
        if (target == hasTarget) return
        hasTarget = target
        if (outputs.firstOrNull()?.connectedTo != null) markDirtyForceUpdateOutputs()
        host.emit(this, if (target) TRIGGERED else RELEASED)
    }

    private companion object {
        const val SET_ONLINE = "SetOnline"
    }
}
