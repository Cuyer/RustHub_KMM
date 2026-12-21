package pl.cuyer.rusthub.presentation.features.electricity.circuits

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectResult
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef

data class CircuitInsertResult(
    val plan: ElectricityPlan,
    /** New element ids in the circuit's part order; null where a part was left out. */
    val elementIds: List<String?>,
    val wiresAdded: Int,
    val partsLeftOut: Int,
)

/**
 * Builds a ready-made circuit into a plan (doc §10.12): its parts land right of the plan,
 * level with its top, with ids after the highest in use. A part the catalog lacks is left
 * out with its wires, and the result counts it.
 */
object CircuitInsert {

    /** Board units between the plan's right edge and the circuit. */
    const val GAP = 250f

    /** Where the circuit's top-left goes: (0, 0) on an empty plan. */
    fun origin(plan: ElectricityPlan): Pair<Float, Float> {
        if (plan.elements.isEmpty()) return 0f to 0f
        return plan.elements.maxOf { it.x } + GAP to plan.elements.minOf { it.y }
    }

    fun insert(
        plan: ElectricityPlan,
        circuit: ElectricityCircuit,
        catalog: Map<String, ElectricityComponent>,
        rules: ElectricityRules,
    ): CircuitInsertResult {
        val (originX, originY) = origin(plan)
        var built = plan
        val ids = circuit.parts.map { part ->
            if (part.shortName !in catalog) return@map null
            val defaults = ElementSettingsSpec.defaults(part.shortName, rules)
            val settings = defaults.copy(
                switchedOn = part.switchedOn ?: defaults.switchedOn,
                branchAmount = part.branchAmount ?: defaults.branchAmount,
                timerSeconds = part.timerSeconds ?: defaults.timerSeconds,
                startLevelPercent = part.startLevelPercent ?: defaults.startLevelPercent,
                waterSource = part.waterSource ?: defaults.waterSource,
                contents = part.contents.ifEmpty { defaults.contents },
                conveyor = part.conveyor ?: defaults.conveyor,
            )
            val (next, id) = PlanEdits.addElement(
                built,
                part.shortName,
                originX + part.x,
                originY + part.y,
                settings,
            )
            built = next
            id
        }
        var wiresAdded = 0
        for (wire in circuit.wires) {
            val from = ids.getOrNull(wire.from) ?: continue
            val to = ids.getOrNull(wire.to) ?: continue
            val result = PlanEdits.connect(
                built,
                catalog,
                PortRef(from, wire.output),
                PortRef(to, wire.input),
            )
            if (result is ConnectResult.Connected) {
                built = result.plan
                wiresAdded++
            }
        }
        return CircuitInsertResult(
            plan = built,
            elementIds = ids,
            wiresAdded = wiresAdded,
            partsLeftOut = ids.count { it == null },
        )
    }
}
