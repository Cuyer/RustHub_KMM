package pl.cuyer.rusthub.presentation.features.electricity.editor

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireColor

/** One end of a wire: an element's port, by the catalog's English port name (spec §2). */
@Immutable
data class PortRef(val elementId: String, val port: String)

/** Why a connection was refused; the board says it in one line (spec §4). */
enum class ConnectRejection { KIND_MISMATCH, NOT_OUTPUT_TO_INPUT, PORT_TAKEN, UNKNOWN_PORT }

sealed interface ConnectResult {
    data class Connected(val plan: ElectricityPlan, val wireId: String) : ConnectResult
    data class Rejected(val reason: ConnectRejection) : ConnectResult
}

/**
 * The editor's plan edits, as pure functions from plan to plan (doc §10.2). Ids are short
 * per-plan sequences, `e1` and `w1`, continuing after the highest one in use. A wire is
 * stored output first and takes its ports' kind; each port holds one wire, as in the game,
 * and an element may be wired into itself (a memory cell's loop).
 */
object PlanEdits {

    /** How far a duplicate lands from its original, on both axes, in board units. */
    const val DUPLICATE_OFFSET = 64f

    fun nextElementId(plan: ElectricityPlan): String =
        "e${nextNumber(plan.elements.map { it.id }, prefix = 'e')}"

    fun nextWireId(plan: ElectricityPlan): String =
        "w${nextNumber(plan.wires.map { it.id }, prefix = 'w')}"

    fun addElement(
        plan: ElectricityPlan,
        shortName: String,
        x: Float,
        y: Float,
        settings: ElementSettings = ElementSettings(),
    ): Pair<ElectricityPlan, String> {
        val id = nextElementId(plan)
        val element = PlacedElement(id, shortName, x, y, settings)
        return plan.copy(elements = plan.elements + element) to id
    }

    fun moveElement(plan: ElectricityPlan, id: String, x: Float, y: Float): ElectricityPlan =
        plan.copy(elements = plan.elements.map { if (it.id == id) it.copy(x = x, y = y) else it })

    /** Removes the element and every wire touching it. */
    fun deleteElement(plan: ElectricityPlan, id: String): ElectricityPlan = plan.copy(
        elements = plan.elements.filterNot { it.id == id },
        wires = plan.wires.filterNot { it.fromElementId == id || it.toElementId == id },
    )

    /** A copy with the same settings, [DUPLICATE_OFFSET] away and unwired; null if [id] is gone. */
    fun duplicateElement(plan: ElectricityPlan, id: String): Pair<ElectricityPlan, String>? {
        val original = plan.elements.firstOrNull { it.id == id } ?: return null
        return addElement(
            plan,
            original.shortName,
            original.x + DUPLICATE_OFFSET,
            original.y + DUPLICATE_OFFSET,
            original.settings,
        )
    }

    fun updateSettings(plan: ElectricityPlan, id: String, settings: ElementSettings) =
        plan.copy(
            elements = plan.elements.map { if (it.id == id) it.copy(settings = settings) else it },
        )

    /** Why [a] and [b] cannot be wired, in the order the checks run; null when they can. */
    fun check(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        a: PortRef,
        b: PortRef,
    ): ConnectRejection? = when (val ends = resolve(plan, catalog, a, b)) {
        is Ends.Refused -> ends.reason
        is Ends.Ordered -> null
    }

    /** Why [port] cannot start a wire: it does not exist or already has one; null when free. */
    fun checkPort(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        port: PortRef,
    ): ConnectRejection? {
        val found = portOf(plan, catalog, port) ?: return ConnectRejection.UNKNOWN_PORT
        return ConnectRejection.PORT_TAKEN.takeIf { isWired(plan, port, found.direction) }
    }

    fun connect(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        a: PortRef,
        b: PortRef,
    ): ConnectResult = when (val ends = resolve(plan, catalog, a, b)) {
        is Ends.Refused -> ConnectResult.Rejected(ends.reason)
        is Ends.Ordered -> {
            val id = nextWireId(plan)
            val wire = Wire(
                id = id,
                fromElementId = ends.output.elementId,
                fromPort = ends.output.port,
                toElementId = ends.input.elementId,
                toPort = ends.input.port,
                kind = ends.kind,
            )
            ConnectResult.Connected(plan.copy(wires = plan.wires + wire), id)
        }
    }

    fun deleteWire(plan: ElectricityPlan, wireId: String): ElectricityPlan =
        plan.copy(wires = plan.wires.filterNot { it.id == wireId })

    fun setWireColor(plan: ElectricityPlan, wireId: String, color: WireColor?): ElectricityPlan =
        plan.copy(wires = plan.wires.map { if (it.id == wireId) it.copy(color = color) else it })

    private sealed interface Ends {
        data class Refused(val reason: ConnectRejection) : Ends
        data class Ordered(val output: PortRef, val input: PortRef, val kind: IoKind) : Ends
    }

    private fun resolve(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        a: PortRef,
        b: PortRef,
    ): Ends {
        val portA = portOf(plan, catalog, a) ?: return Ends.Refused(ConnectRejection.UNKNOWN_PORT)
        val portB = portOf(plan, catalog, b) ?: return Ends.Refused(ConnectRejection.UNKNOWN_PORT)
        if (portA.direction == portB.direction) {
            return Ends.Refused(ConnectRejection.NOT_OUTPUT_TO_INPUT)
        }
        if (portA.kind != portB.kind) return Ends.Refused(ConnectRejection.KIND_MISMATCH)
        val (output, input) = if (portA.direction == PortDirection.OUTPUT) a to b else b to a
        val taken = isWired(plan, output, PortDirection.OUTPUT) ||
            isWired(plan, input, PortDirection.INPUT)
        if (taken) return Ends.Refused(ConnectRejection.PORT_TAKEN)
        return Ends.Ordered(output, input, portA.kind)
    }

    /** A port already holding its one wire. */
    private fun isWired(plan: ElectricityPlan, ref: PortRef, direction: PortDirection) =
        plan.wires.any { wire ->
            if (direction == PortDirection.OUTPUT) {
                wire.fromElementId == ref.elementId && wire.fromPort == ref.port
            } else {
                wire.toElementId == ref.elementId && wire.toPort == ref.port
            }
        }

    private fun portOf(
        plan: ElectricityPlan,
        catalog: Map<String, ElectricityComponent>,
        ref: PortRef,
    ): IoPort? {
        val element = plan.elements.firstOrNull { it.id == ref.elementId } ?: return null
        return catalog[element.shortName]?.ports?.firstOrNull { it.name == ref.port }
    }

    private fun nextNumber(ids: List<String>, prefix: Char): Int = ids
        .mapNotNull { id ->
            if (id.length > 1 && id[0] == prefix) id.substring(1).toIntOrNull() else null
        }
        .maxOrNull()
        ?.plus(1)
        ?: 1
}
