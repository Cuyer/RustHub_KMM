package pl.cuyer.rusthub.presentation.features.electricity.plans

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ConnectResult
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElementSettingsSpec
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.SlotStack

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

    /** Part, x, y. Three columns, top to bottom, so a portrait phone shows it whole. */
    private val SHOWCASE_PARTS = listOf(
        Triple("electric.solarpanel.large", 0f, 0f),
        Triple("electric.battery.rechargable.large", 0f, 190f),
        Triple("electric.splitter", 0f, 380f),
        Triple("ceilinglight", 0f, 570f),
        Triple("autoturret", 0f, 760f),
        Triple(LARGE_BOX, 250f, 380f),
        Triple(IndustrialParts.CONVEYOR, 250f, 570f),
        Triple(FURNACE, 250f, 760f),
        Triple("water.catcher.large", 500f, 190f),
        Triple("electric.sprinkler", 500f, 380f),
        Triple("electric.sprinkler", 500f, 570f),
    )

    /** From part index + output port, to part index + input port. */
    private val SHOWCASE_WIRES = listOf(
        ShowcaseWire(0, "Electric Output", 1, "Power In"),
        ShowcaseWire(1, "Power Output", 2, "Power In"),
        ShowcaseWire(2, "Power Out 1", 3, "Power In"),
        ShowcaseWire(3, "Passthrough", 4, "Power In"),
        ShowcaseWire(2, "Power Out 2", 6, "Power In"),
        ShowcaseWire(5, "Industrial Out", 6, "Industrial Input"),
        ShowcaseWire(6, "Industrial Output", 7, "Industrial In"),
        ShowcaseWire(8, "Water Out", 9, "Water In"),
        ShowcaseWire(9, "Passthrough", 10, "Water In"),
    )

    private data class ShowcaseWire(
        val from: Int,
        val output: String,
        val to: Int,
        val input: String,
    )

    /**
     * A small, readable base circuit for the store screenshots, one column per system: solar
     * into a battery for a light and an auto turret, a conveyor feeding ore and wood to a
     * furnace, and a water catcher for two sprinklers. Seeded only into an empty plan list
     * under the automation flag. [catalog] is the io catalog, which has no containers: they
     * take the adaptor's ports, and the editor names them from the storage lists. A part
     * neither knows is left out with its wires, so a catalog change degrades the picture
     * instead of failing the seed.
     */
    fun showcasePlan(
        catalog: Map<String, ElectricityComponent>,
        id: String,
        nowMs: Long,
        name: String,
    ): ElectricityPlan {
        val adaptor = catalog[IndustrialParts.ADAPTOR]
        val parts = if (adaptor == null) {
            catalog
        } else {
            catalog + IndustrialParts.containers.keys.associateWith { adaptor.copy(shortName = it) }
        }
        var plan = ElectricityPlan(id = id, name = name, createdAtMs = nowMs, updatedAtMs = nowMs)
        val placed = arrayOfNulls<String>(SHOWCASE_PARTS.size)
        SHOWCASE_PARTS.forEachIndexed { index, (shortName, x, y) ->
            if (shortName !in parts) return@forEachIndexed
            val (next, elementId) = PlanEdits.addElement(
                plan,
                shortName,
                x = x,
                y = y,
                settings = showcaseSettings(shortName),
            )
            plan = next
            placed[index] = elementId
        }
        SHOWCASE_WIRES.forEach { wire ->
            val from = placed[wire.from] ?: return@forEach
            val to = placed[wire.to] ?: return@forEach
            val result = PlanEdits.connect(
                plan,
                parts,
                PortRef(from, wire.output),
                PortRef(to, wire.input),
            )
            if (result is ConnectResult.Connected) plan = result.plan
        }
        return plan
    }

    /** Everything working at the frame's noon, on a full battery. */
    private fun showcaseSettings(shortName: String): ElementSettings {
        val defaults = ElementSettingsSpec.defaults(shortName, ElectricityRules.Default)
        return when (shortName) {
            "electric.battery.rechargable.large" -> defaults.copy(startLevelPercent = 100)
            "water.catcher.large" -> defaults.copy(startLevelPercent = 100)
            IndustrialParts.CONVEYOR -> defaults.copy(switchedOn = true)
            LARGE_BOX -> defaults.copy(
                contents = listOf(
                    SlotStack(0, "metal.ore", 1000),
                    SlotStack(1, "sulfur.ore", 1000),
                    SlotStack(2, "wood", 1000),
                ),
            )
            else -> defaults
        }
    }

    private const val LARGE_BOX = "box.wooden.large"
    private const val FURNACE = "furnace"

    private fun ElectricityComponent.ports(direction: PortDirection): List<String> =
        ports.filter { it.direction == direction }.map { it.name }

    private fun distanceSquared(a: PlacedElement, b: PlacedElement): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return dx * dx + dy * dy
    }
}
