package pl.cuyer.rusthub.domain.model.electricity

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** The game's `IOType`, one per kind of link (docs/electricity-planner.md §3.1). */
@Serializable
enum class IoKind { ELECTRIC, FLUID, KINETIC, INDUSTRIAL, GENERIC }

enum class PortDirection { INPUT, OUTPUT }

/** One catalog port. [name] is the game's `IOSlot.niceName`, which plans reference. */
@Immutable
data class IoPort(val name: String, val direction: PortDirection, val kind: IoKind)

/** A catalog item with ports: what the planner can place (doc §2). */
@Immutable
data class ElectricityComponent(
    val shortName: String,
    val name: String,
    val iconUrl: String?,
    val kinds: Set<IoKind>,
    val consumption: Int?,
    val generation: Int?,
    val ports: List<IoPort>,
) {
    /** INPUT ports in catalog order; the index is the game's input slot. */
    val inputs: List<IoPort> = ports.filter { it.direction == PortDirection.INPUT }

    /** OUTPUT ports in catalog order; the index is the game's output slot. */
    val outputs: List<IoPort> = ports.filter { it.direction == PortDirection.OUTPUT }
}
