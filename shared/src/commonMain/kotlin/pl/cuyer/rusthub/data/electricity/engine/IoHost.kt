package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.SimulationEvent
import pl.cuyer.rusthub.domain.model.electricity.SimulationEventType
import kotlin.random.Random

/** What an entity sees of the server: the frame, the queues, invokes and the sky. */
interface IoHost {
    val frame: Long
    val rules: ElectricityRules

    /** The only randomness an entity may use; seeded with 0 per simulation. */
    val random: Random
    val gameSeconds: Double
    val hourOfDay: Double
    val raining: Boolean
    val clock: GameClock

    /** The plan's RF frequencies (§7.27). */
    val rf: RfRegistry

    /** The game's `_processQueues[GetQueueType()].Enqueue(this)`. */
    fun enqueue(entity: IoEntity)

    fun invoke(entity: IoEntity, method: String, delaySeconds: Double)

    fun invokeRepeating(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double,
    )

    /**
     * `InvokeRandomized`: like [invokeRepeating], each repeat moved by up to [randomSeconds]
     * either way, drawn from [random] (doc §11.4).
     */
    fun invokeRandomized(
        entity: IoEntity,
        method: String,
        delaySeconds: Double,
        repeatSeconds: Double,
        randomSeconds: Double,
    )

    fun cancelInvoke(entity: IoEntity, method: String)

    fun isInvoking(entity: IoEntity, method: String): Boolean

    /** Logs [type] for [entity]; [relatedId] and [filterIndex] as [SimulationEvent] says. */
    fun emit(
        entity: IoEntity,
        type: SimulationEventType,
        relatedId: String? = null,
        filterIndex: Int? = null,
    )

    /** `IndustrialEntity.Queue.Add`: [entity]'s job runs once at this frame's industrial step. */
    fun enqueueIndustrial(entity: IoEntity)

    /** One conveyor move, for the transfer log. */
    fun recordTransfer(transfer: ItemTransfer)

    /** A new id for one `SendChangedToRoot` walk, which marks the entities it passes. */
    fun nextRootWalk(): Long

    /** [entity]'s power flag or level changed: its watch looks again after the frame. */
    fun onWatchedChange(entity: IoEntity)
}
