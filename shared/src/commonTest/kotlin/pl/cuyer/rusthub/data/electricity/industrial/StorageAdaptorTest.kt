package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.furnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericSource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.largeFurnace
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.engine.ProblemFinder
import pl.cuyer.rusthub.data.electricity.engine.Simulation
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType.LISTS_MISSING
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import pl.cuyer.rusthub.data.electricity.CatalogFixtures

/** Doc §11.2. */
class StorageAdaptorTest {
    private fun Simulation.adaptor(id: String) = entity(id) as IndustrialStorageAdaptor

    @Test
    fun `the adaptor needs 1 rW and passes the rest through`() {
        val plan = PlanBuilder().apply {
            add(genericSource, "s")
            add(woodBox, "b")
            add(woodBox, "b2")
            add(genericConsumer, "c")
            wire("s", "Power Out A", "b", "Power In")
            wire("b", "Industrial Out", "b2", "Industrial In")
            wire("b", "Passthrough", "c", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(3.0)

        val box = sim.snapshot().elements.getValue("b")
        assertEquals(100, box.input)
        assertEquals(1, box.needed)
        assertTrue(box.powered)
        assertEquals(99, sim.snapshot().elements.getValue("c").input)
    }

    @Test
    fun `an adaptor on a box offers every slot both ways`() {
        val sim = simOf(PlanBuilder().apply { add(woodBox, "b") }.build())

        assertEquals(0..17, sim.adaptor("b").inputSlotRange())
        assertEquals(0..17, sim.adaptor("b").outputSlotRange())
    }

    @Test
    fun `an adaptor on a furnace takes in through fuel and input and gives out from its outputs`() {
        val sim = simOf(
            PlanBuilder().apply {
                add(furnace, "f")
                add(largeFurnace, "l")
            }.build(),
        )

        assertEquals(0..2, sim.adaptor("f").inputSlotRange())
        assertEquals(3..5, sim.adaptor("f").outputSlotRange())
        assertEquals(0..6, sim.adaptor("l").inputSlotRange())
        assertEquals(7..16, sim.adaptor("l").outputSlotRange())
    }

    @Test
    fun `a container without storage data waits for the lists and the rest still runs`() {
        val plan = PlanBuilder().apply {
            add(furnace, "f")
            add(genericSource, "s")
            add(genericConsumer, "c")
            wire("s", "Power Out A", "c", "Power In")
        }.build()
        val sim = simOf(plan, storage = StorageCatalog.Empty)

        sim.advanceSeconds(3.0)

        assertEquals(listOf(PlanProblem(LISTS_MISSING, elementId = "f")), sim.buildProblems)
        assertTrue(sim.snapshot().elements.getValue("c").powered)
    }

    @Test
    fun `an electric furnace without the lists still draws its 3 rW as a plain part`() {
        val io = CatalogFixtures.electricFurnace
        val plan = PlanBuilder().apply {
            add(genericSource, "s")
            add(io, "f")
            wire("s", "Power Out A", "f", "Power In")
        }.build()
        val sim = simOf(
            plan,
            catalog = mapOf("test.source" to genericSource, "electric.furnace" to io),
            storage = StorageCatalog.Empty,
        )

        sim.advanceSeconds(3.0)

        assertEquals(emptyList(), sim.buildProblems)
        assertTrue(sim.snapshot().elements.getValue("f").powered)
        assertEquals(3, sim.snapshot().totals.usedRw)
    }

    @Test
    fun `a container starts with its start contents`() {
        val contents = listOf(SlotStack(0, "wood", 500), SlotStack(4, "stones", 20))
        val plan = PlanBuilder().apply {
            add(woodBox, "b", ElementSettings(contents = contents))
        }.build()

        val sim = simOf(plan)

        assertEquals(contents, sim.adaptor("b").container.stacks())
    }

    @Test
    fun `an unpowered container is no problem`() {
        val sim = simOf(PlanBuilder().apply { add(woodBox, "b") }.build())

        assertEquals(emptyList(), ProblemFinder.find(sim))
    }

    @Test
    fun `industrial splitters and combiners take no power`() {
        val plan = PlanBuilder().apply {
            add(industrialSplitter, "sp")
            add(industrialCombiner, "cm")
            wire("cm", "Industrial Out", "sp", "Industrial In")
        }.build()

        val sim = simOf(plan)

        assertNull(assertNotNull(sim.entity("sp")).mainPowerInput())
        assertNull(assertNotNull(sim.entity("cm")).mainPowerInput())
        assertEquals(emptyList(), ProblemFinder.find(sim))
    }
}
