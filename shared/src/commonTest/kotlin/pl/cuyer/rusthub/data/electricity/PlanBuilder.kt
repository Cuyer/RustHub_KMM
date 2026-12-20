package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoEntityFactory
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.domain.model.electricity.WireColor

/** Builds test plans; wire ids run w1, w2, … and a wire's kind is its source port's. */
class PlanBuilder {
    private val elements = mutableListOf<PlacedElement>()
    private val components = mutableMapOf<String, ElectricityComponent>()
    private val wires = mutableListOf<Wire>()

    fun add(
        component: ElectricityComponent,
        id: String,
        settings: ElementSettings = ElementSettings(),
    ): String {
        elements += PlacedElement(id, component.shortName, x = 0f, y = 0f, settings = settings)
        components[id] = component
        return id
    }

    fun wire(
        from: String,
        fromPort: String,
        to: String,
        toPort: String,
        color: WireColor? = null,
    ): String {
        val kind = components[from]?.ports
            ?.firstOrNull { it.name == fromPort && it.direction == PortDirection.OUTPUT }
            ?.kind ?: IoKind.ELECTRIC
        val id = "w${wires.size + 1}"
        wires += Wire(id, from, fromPort, to, toPort, kind, color)
        return id
    }

    fun build(startHour: Double = 12.0): ElectricityPlan = ElectricityPlan(
        id = "plan",
        name = "test",
        createdAtMs = 0,
        updatedAtMs = 0,
        startHour = startHour,
        elements = elements.toList(),
        wires = wires.toList(),
    )
}

fun simOf(
    plan: ElectricityPlan,
    rules: ElectricityRules = ElectricityRules.Default,
    catalog: Map<String, ElectricityComponent> = CatalogFixtures.all,
    factory: (EntitySpec) -> IoEntity? = IoEntityFactory::create,
    storage: StorageCatalog = TestStorage.catalog,
): Simulation = Simulation.create(plan, catalog, rules, factory, storage)

/** Steps [frames] frames one by one. */
fun Simulation.step(frames: Int) = repeat(frames) { stepFrame() }

/** [source] as element "s", its first output wired to a generic consumer "c" (wire "w1"). */
fun sourceToConsumer(
    source: ElectricityComponent,
    settings: ElementSettings = ElementSettings(),
    startHour: Double = 12.0,
): ElectricityPlan = PlanBuilder().apply {
    add(source, "s", settings)
    add(CatalogFixtures.genericConsumer, "c")
    wire("s", source.outputs.first().name, "c", "Power In")
}.build(startHour)
