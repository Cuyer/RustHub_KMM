package pl.cuyer.rusthub.presentation.features.electricity.circuits

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.domain.model.electricity.WaterSource

/**
 * One part of a ready-made circuit: a catalog item at a spot relative to the circuit's top
 * left, with the few settings a circuit needs set; null keeps the part's default.
 */
@Immutable
data class CircuitPart(
    val shortName: String,
    val x: Float,
    val y: Float,
    val switchedOn: Boolean? = null,
    val branchAmount: Int? = null,
    val timerSeconds: Int? = null,
    val startLevelPercent: Int? = null,
    val waterSource: WaterSource? = null,
)

/** A wire from part [from]'s [output] to part [to]'s [input], by the catalog's port names. */
@Immutable
data class CircuitWire(val from: Int, val output: String, val to: Int, val input: String)

/** A ready-made circuit the palette offers (doc §10.12). */
@Immutable
data class ElectricityCircuit(
    val id: String,
    val name: StringResource,
    val description: StringResource,
    val parts: List<CircuitPart>,
    val wires: List<CircuitWire>,
)
