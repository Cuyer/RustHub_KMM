package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/** The game's `IRFObject`: something on a frequency. */
interface RfObject {
    /** `RFSignalUpdate`: the frequency started or stopped broadcasting. */
    fun rfSignalUpdate(on: Boolean)
}

/**
 * Port of the game's `RFManager` (docs/electricity-planner.md §7.27), one per simulation since a
 * plan is one base. Listeners hear a change at once; what they do about it queues as usual.
 */
class RfRegistry {
    private val listeners = mutableMapOf<Int, MutableSet<RfObject>>()
    private val broadcasters = mutableMapOf<Int, MutableSet<RfObject>>()
    private val broadcasting = mutableSetOf<Int>()

    /** `_isFrequencyBroadcasting`. */
    fun isActive(frequency: Int): Boolean = frequency in broadcasting

    /** `AddListener`: a new listener hears whether its frequency is broadcasting. */
    fun listen(frequency: Int, listener: RfObject) {
        if (listeners.getOrPut(frequency) { mutableSetOf() }.add(listener)) {
            listener.rfSignalUpdate(isActive(frequency))
        }
    }

    /** `RemoveListener`: a listener that leaves hears off. */
    fun unlisten(frequency: Int, listener: RfObject) {
        if (listeners[frequency]?.remove(listener) == true) listener.rfSignalUpdate(false)
    }

    /**
     * `AddBroadcaster` when [on], else `RemoveBroadcaster`: listeners hear the first broadcaster
     * start and the last one stop.
     */
    fun setBroadcasting(frequency: Int, broadcaster: RfObject, on: Boolean) {
        val set = broadcasters.getOrPut(frequency) { mutableSetOf() }
        if (on) {
            if (set.add(broadcaster) && broadcasting.add(frequency)) {
                updateListeners(frequency, true)
            }
        } else if (set.remove(broadcaster) && set.isEmpty()) {
            broadcasting.remove(frequency)
            updateListeners(frequency, false)
        }
    }

    /**
     * This registry for a copied simulation: the same frequencies, in the same order, with
     * each object replaced by [copyOf] it.
     */
    fun copy(copyOf: (RfObject) -> RfObject): RfRegistry = RfRegistry().also { twin ->
        listeners.forEach { (frequency, set) ->
            twin.listeners[frequency] = set.mapTo(mutableSetOf(), copyOf)
        }
        broadcasters.forEach { (frequency, set) ->
            twin.broadcasters[frequency] = set.mapTo(mutableSetOf(), copyOf)
        }
        twin.broadcasting += broadcasting
    }

    /** `UpdateListenersForFrequency`. */
    private fun updateListeners(frequency: Int, on: Boolean) {
        listeners[frequency]?.forEach { it.rfSignalUpdate(on) }
    }

    companion object {
        /** `ClampFrequency`. */
        fun clampFrequency(frequency: Int, rules: ElectricityRules): Int = IoEntity.clamp(
            frequency,
            rules.param(RuleKeys.RF_MIN_FREQUENCY).toInt(),
            rules.param(RuleKeys.RF_MAX_FREQUENCY).toInt(),
        )
    }
}
