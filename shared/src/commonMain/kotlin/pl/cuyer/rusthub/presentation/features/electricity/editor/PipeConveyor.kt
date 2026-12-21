package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement

/**
 * The conveyor whose filter says what flows through pipe [wireId] (doc §10.13): the nearest
 * conveyor upstream, walking back through splitters, combiners and containers, as the engine's
 * container walk does (§11.3); for a pipe that feeds a conveyor, the nearest conveyor
 * downstream, which pulls through it. Null when no conveyor moves items through the pipe.
 */
fun pipeConveyor(plan: ElectricityPlan, wireId: String): String? {
    val wire = plan.wires.firstOrNull { it.id == wireId && it.kind == IoKind.INDUSTRIAL }
        ?: return null
    val elements = plan.elements.associateBy(PlacedElement::id)
    return nearestConveyor(plan, elements, wire.fromElementId, upstream = true)
        ?: nearestConveyor(plan, elements, wire.toElementId, upstream = false)
}

private fun nearestConveyor(
    plan: ElectricityPlan,
    elements: Map<String, PlacedElement>,
    start: String,
    upstream: Boolean,
): String? {
    val seen = HashSet<String>()
    val pending = ArrayDeque(listOf(start))
    while (pending.isNotEmpty()) {
        val id = pending.removeFirst()
        if (!seen.add(id)) continue
        when (elements[id]?.shortName) {
            IndustrialParts.CONVEYOR -> return id
            // A splitter, a combiner or a container passes items on; nothing else does.
            in passOn -> plan.wires
                .filter { wire ->
                    wire.kind == IoKind.INDUSTRIAL &&
                        (if (upstream) wire.toElementId else wire.fromElementId) == id
                }
                .forEach { wire ->
                    pending += if (upstream) wire.fromElementId else wire.toElementId
                }
        }
    }
    return null
}

private val passOn =
    setOf(IndustrialParts.SPLITTER, IndustrialParts.COMBINER) + IndustrialParts.containers.keys
