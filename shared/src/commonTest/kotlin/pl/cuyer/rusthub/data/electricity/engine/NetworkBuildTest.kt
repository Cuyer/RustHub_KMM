package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.INVALID_WIRE
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.UNKNOWN_ELEMENT
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.UNKNOWN_PORT
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NetworkBuildTest {

    private val fluidSink = ElectricityComponent(
        shortName = "test.sink",
        name = "Test Sink",
        iconUrl = null,
        kinds = setOf(IoKind.FLUID),
        consumption = 1,
        generation = null,
        ports = listOf(IoPort("Water In", PortDirection.INPUT, IoKind.FLUID)),
    )

    @Test
    fun `wires connect slots by port name`() {
        val plan = PlanBuilder().apply {
            add(CatalogFixtures.genericSource, "s")
            add(CatalogFixtures.genericConsumer, "c")
            wire("s", "Power Out B", "c", "Power In")
        }.build()

        val sim = simOf(plan)

        val input = sim.entity("c")!!.inputs.single { it.name == "Power In" }
        val output = sim.entity("s")!!.outputs.single { it.name == "Power Out B" }
        assertSame(sim.entity("s"), input.connectedTo)
        assertEquals(1, input.connectedToSlot)
        assertSame(sim.entity("c"), output.connectedTo)
        assertEquals(0, output.connectedToSlot)
        assertEquals("w1", output.wireId)
        assertEquals("w1", input.wireId)
        assertTrue(sim.buildProblems.isEmpty())
    }

    @Test
    fun `unknown element and unknown port become problems`() {
        val builder = PlanBuilder()
        builder.add(CatalogFixtures.genericSource, "s")
        builder.add(CatalogFixtures.genericConsumer, "c")
        builder.add(CatalogFixtures.genericConsumer.copy(shortName = "does.not.exist"), "ghost")
        val toGhost = builder.wire("s", "Power Out B", "ghost", "Power In")
        val toNope = builder.wire("s", "Power Out A", "c", "Nope")

        val sim = simOf(builder.build())

        assertEquals(
            listOf(
                PlanProblem(UNKNOWN_ELEMENT, elementId = "ghost"),
                PlanProblem(UNKNOWN_PORT, wireId = toNope),
            ),
            sim.buildProblems,
        )
        assertEquals(listOf("s", "c"), sim.entities.map { it.id })
        assertTrue(toGhost !in sim.snapshot().wires)
    }

    @Test
    fun `invalid wires are dropped and reported`() {
        val builder = PlanBuilder()
        builder.add(CatalogFixtures.genericSource, "s")
        builder.add(CatalogFixtures.genericConsumer, "c")
        builder.add(CatalogFixtures.genericConsumer, "d")
        builder.add(CatalogFixtures.genericConsumer, "e")
        builder.add(fluidSink, "f")
        val first = builder.wire("s", "Power Out A", "c", "Power In")
        val occupied = builder.wire("s", "Power Out B", "c", "Power In")
        val kinds = builder.wire("c", "Power Out", "f", "Water In")
        val self = builder.wire("d", "Power Out", "d", "Power In")
        val backwards = builder.wire("e", "Power In", "d", "Power Out")

        val sim = simOf(
            builder.build(),
            catalog = CatalogFixtures.all + (fluidSink.shortName to fluidSink),
            factory = { spec ->
                if (spec.component == fluidSink) IoEntity(spec) else IoEntityFactory.create(spec)
            },
        )

        assertEquals(
            listOf(occupied, kinds, self, backwards).map { PlanProblem(INVALID_WIRE, wireId = it) },
            sim.buildProblems,
        )
        assertEquals(first, sim.entity("c")!!.inputs.single().wireId)
        assertEquals(setOf(first), sim.snapshot().wires.keys)
    }

    @Test
    fun `hidden components are not built`() {
        val hopper = ElectricityComponent(
            shortName = "hopper",
            name = "Hopper",
            iconUrl = null,
            kinds = setOf(IoKind.ELECTRIC, IoKind.INDUSTRIAL),
            consumption = 8,
            generation = null,
            ports = listOf(
                IoPort("Power In", PortDirection.INPUT, IoKind.ELECTRIC),
                IoPort("Industrial Out", PortDirection.OUTPUT, IoKind.INDUSTRIAL),
            ),
        )
        val plan = PlanBuilder().apply { add(hopper, "hopper") }.build()

        val sim = simOf(plan, catalog = CatalogFixtures.all + (hopper.shortName to hopper))

        assertEquals(listOf(PlanProblem(UNKNOWN_ELEMENT, elementId = "hopper")), sim.buildProblems)
        assertTrue(sim.entities.isEmpty())
    }
}
