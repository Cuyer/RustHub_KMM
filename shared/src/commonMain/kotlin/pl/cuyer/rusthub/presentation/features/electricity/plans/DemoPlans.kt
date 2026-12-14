package pl.cuyer.rusthub.presentation.features.electricity.plans

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectResult
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef

/** Plans made in code: the debug builds' board performance check (Ruling 13). */
object DemoPlans {

    /** Debug builds only, so it is not translated. */
    const val STRESS_PLAN_NAME = "100-element test plan"

    private const val ELEMENTS = 100
    private const val ROWS = 10
    private const val MAX_WIRES = 150
    private const val COLUMN_GAP = 200f
    private const val ROW_GAP = 140f

    private val PARTS = listOf(
        "electric.fuelgenerator.small",
        "electric.battery.rechargable.small",
        "electrical.branch",
        "electric.splitter",
        "electrical.combiner",
        "electric.switch",
        "electric.simplelight",
    )

    /**
     * Ten columns of ten elements, cycling [PARTS]. Each input is wired from the nearest
     * earlier element with a free output that connects, until [MAX_WIRES] or nothing fits;
     * wires only run from earlier elements to later ones, so the plan has no loops.
     */
    fun stressPlan(
        catalog: Map<String, ElectricityComponent>,
        id: String,
        nowMs: Long,
    ): ElectricityPlan {
        var plan = ElectricityPlan(
            id = id,
            name = STRESS_PLAN_NAME,
            createdAtMs = nowMs,
            updatedAtMs = nowMs,
        )
        val parts = PARTS.filter { it in catalog }
        if (parts.isEmpty()) return plan
        repeat(ELEMENTS) { index ->
            val shortName = parts[index % parts.size]
            plan = PlanEdits.addElement(
                plan,
                shortName,
                x = (index / ROWS) * COLUMN_GAP,
                y = (index % ROWS) * ROW_GAP,
                settings = ElementSettingsSpec.defaults(shortName, ElectricityRules.Default),
            ).first
        }
        val elements = plan.elements
        elements.forEachIndexed { index, element ->
            val sources = elements.subList(0, index).sortedBy { distanceSquared(it, element) }
            for (input in catalog.getValue(element.shortName).ports(PortDirection.INPUT)) {
                if (plan.wires.size >= MAX_WIRES) return plan
                val target = PortRef(element.id, input)
                plan = sources.firstNotNullOfOrNull { source ->
                    catalog.getValue(source.shortName).ports(PortDirection.OUTPUT)
                        .firstNotNullOfOrNull { output ->
                            val from = PortRef(source.id, output)
                            (PlanEdits.connect(plan, catalog, from, target) as?
                                ConnectResult.Connected)?.plan
                        }
                } ?: plan
            }
        }
        return plan
    }

    private fun ElectricityComponent.ports(direction: PortDirection): List<String> =
        ports.filter { it.direction == direction }.map { it.name }

    private fun distanceSquared(a: PlacedElement, b: PlacedElement): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return dx * dx + dy * dy
    }
}
