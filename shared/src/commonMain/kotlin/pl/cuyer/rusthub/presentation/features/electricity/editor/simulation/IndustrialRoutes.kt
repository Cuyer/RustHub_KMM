package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.Wire

/** How long one item token takes along its route, in real milliseconds (doc §10.13). */
const val TOKEN_FLIGHT_MS = 1_200L

/** Tokens in flight on one route at most; the rest of a fast run is counted, not drawn. */
const val MAX_TOKENS_PER_ROUTE = 3

/** One item on its way: [route] is the pipes from source to destination, in order. */
@Immutable
data class ItemToken(
    val id: Long,
    val route: List<String>,
    val item: String,
    /** When it set off, on the view model's monotonic clock. */
    val startMs: Long,
)

/**
 * The pipes an item takes in [transfer]: from its source container to the conveyor, then on to
 * its destination, through splitters and combiners. Null when the plan has no such path.
 */
fun industrialRoute(plan: ElectricityPlan, transfer: ItemTransfer): List<String>? {
    val elements = plan.elements.associate { it.id to it.shortName }
    val toConveyor = pipePath(plan, elements, transfer.fromId, transfer.conveyorId) ?: return null
    val onward = pipePath(plan, elements, transfer.conveyorId, transfer.toId) ?: return null
    return toConveyor + onward
}

/**
 * The tokens still flying at [nowMs] after [arrivals] set off: each flies [TOKEN_FLIGHT_MS].
 * A route holds at most [MAX_TOKENS_PER_ROUTE]: those in flight finish, and arrivals beyond
 * that are counted in the log, not drawn (spec B5), so a token never vanishes midway.
 */
fun flyTokens(current: List<ItemToken>, arrivals: List<ItemToken>, nowMs: Long): List<ItemToken> =
    (current + arrivals)
        .filter { nowMs - it.startMs < TOKEN_FLIGHT_MS }
        .groupBy { it.route }
        .values
        .flatMap { it.sortedBy(ItemToken::id).take(MAX_TOKENS_PER_ROUTE) }
        .sortedBy { it.id }

/**
 * The shortest chain of pipes from [from] to [to] through splitters, combiners and
 * containers, which the engine's container walk passes too (doc §11.3); never a conveyor.
 */
private fun pipePath(
    plan: ElectricityPlan,
    elements: Map<String, String>,
    from: String,
    to: String,
): List<String>? {
    val reachedBy = HashMap<String, Wire>()
    val seen = hashSetOf(from)
    val pending = ArrayDeque(listOf(from))
    while (pending.isNotEmpty() && to !in reachedBy) {
        val id = pending.removeFirst()
        if (id != from && elements[id] !in passThrough) continue
        for (wire in plan.wires) {
            if (wire.kind != IoKind.INDUSTRIAL || wire.fromElementId != id) continue
            if (!seen.add(wire.toElementId)) continue
            reachedBy[wire.toElementId] = wire
            pending += wire.toElementId
        }
    }
    if (to !in reachedBy) return null
    val path = ArrayDeque<String>()
    var at = to
    while (at != from) {
        val wire = reachedBy.getValue(at)
        path.addFirst(wire.id)
        at = wire.fromElementId
    }
    return path.toList()
}

private val passThrough =
    setOf(IndustrialParts.SPLITTER, IndustrialParts.COMBINER) + IndustrialParts.containers.keys
