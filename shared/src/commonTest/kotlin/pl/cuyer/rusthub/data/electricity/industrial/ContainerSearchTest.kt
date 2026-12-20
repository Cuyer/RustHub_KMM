package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialCombiner
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialConveyor
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.industrialSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.woodBox
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.data.electricity.engine.EntitySpec
import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.IoEntityFactory
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.data.electricity.engine.industrial.ContainerInputOutput
import pl.cuyer.rusthub.data.electricity.engine.industrial.findContainerSource
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind.ELECTRIC
import pl.cuyer.rusthub.domain.model.electricity.IoKind.INDUSTRIAL
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.INPUT
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.OUTPUT
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.StorageContainer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Doc §11.3. */
class ContainerSearchTest {

    /** A storage with three industrial inputs, as stage 2's crafter has (doc §11.3). */
    private val multiStorage = ElectricityComponent(
        shortName = "test.multistorage",
        name = "Test Storage",
        iconUrl = null,
        kinds = setOf(ELECTRIC, INDUSTRIAL),
        consumption = 1,
        generation = null,
        ports = listOf(
            IoPort("Industrial In 1", INPUT, INDUSTRIAL),
            IoPort("Industrial In 2", INPUT, INDUSTRIAL),
            IoPort("Industrial In 3", INPUT, INDUSTRIAL),
            IoPort("Power In", INPUT, ELECTRIC),
            IoPort("Industrial Out", OUTPUT, INDUSTRIAL),
        ),
    )
    private val storage = TestStorage.catalog.copy(
        containers = TestStorage.catalog.containers +
            (multiStorage.shortName to StorageContainer(multiStorage.shortName, "", null, 10, 1)),
    )
    private val catalog = CatalogFixtures.all + (multiStorage.shortName to multiStorage)

    /** The conveyor is walked from, so it must build whether or not it has a class yet. */
    private fun factory(spec: EntitySpec): IoEntity? = when (spec.component.shortName) {
        multiStorage.shortName -> IndustrialStorageAdaptor(spec)
        IndustrialParts.CONVEYOR -> IoEntityFactory.create(spec) ?: IoEntity(spec)
        else -> IoEntityFactory.create(spec)
    }

    /** What [from]'s walk finds, as the conveyor starts it: element id and stack size. */
    private fun walk(plan: ElectricityPlan, from: String, input: Boolean): List<Pair<String, Int>> {
        val sim = simOf(plan, catalog = catalog, factory = ::factory, storage = storage)
        val found = mutableListOf<ContainerInputOutput>()
        val depth = sim.rules.param(RuleKeys.CONTAINER_SOURCE_DEPTH).toInt()
        assertNotNull(sim.entity(from)).findContainerSource(
            found = found,
            depth = depth,
            input = input,
            maxStackSize = if (input) 0 else MAX_STACK_SIZE_PER_MOVE,
        )
        return found.map { it.storage.id to it.maxStackSize }
    }

    @Test
    fun `a conveyor finds the box on its input pipe`() {
        val plan = PlanBuilder().apply {
            add(woodBox, "a")
            add(industrialConveyor, "c")
            wire("a", "Industrial Out", "c", "Industrial Input")
        }.build()

        assertEquals(listOf("a" to 0), walk(plan, "c", input = true))
    }

    @Test
    fun `a splitter divides the stack size by its industrial outputs`() {
        val direct = PlanBuilder().apply {
            add(industrialConveyor, "c")
            add(woodBox, "a")
            wire("c", "Industrial Output", "a", "Industrial In")
        }.build()
        val split = PlanBuilder().apply {
            add(industrialConveyor, "c")
            add(industrialSplitter, "s")
            add(woodBox, "a")
            add(woodBox, "b")
            wire("c", "Industrial Output", "s", "Industrial In")
            wire("s", "Industrial Out 1", "a", "Industrial In")
            wire("s", "Industrial Out 2", "b", "Industrial In")
        }.build()

        assertEquals(listOf("a" to 128), walk(direct, "c", input = false))
        assertEquals(listOf("a" to 42, "b" to 42), walk(split, "c", input = false))
    }

    @Test
    fun `the walk passes combiners and splitters and stops at a conveyor`() {
        val plan = PlanBuilder().apply {
            add(industrialConveyor, "c1")
            add(industrialCombiner, "m")
            add(industrialSplitter, "s")
            add(woodBox, "a")
            add(industrialConveyor, "c2")
            add(woodBox, "b")
            wire("c1", "Industrial Output", "m", "Industrial In 1")
            wire("m", "Industrial Out", "s", "Industrial In")
            wire("s", "Industrial Out 1", "a", "Industrial In")
            wire("s", "Industrial Out 2", "c2", "Industrial Input")
            wire("c2", "Industrial Output", "b", "Industrial In")
        }.build()

        assertEquals(listOf("a" to 42), walk(plan, "c1", input = false))
    }

    @Test
    fun `a storage is found at most twice`() {
        val plan = PlanBuilder().apply {
            add(industrialConveyor, "c")
            add(industrialSplitter, "s")
            add(multiStorage, "x")
            wire("c", "Industrial Output", "s", "Industrial In")
            (1..3).forEach { wire("s", "Industrial Out $it", "x", "Industrial In $it") }
        }.build()

        assertEquals(listOf("x" to 42, "x" to 42), walk(plan, "c", input = false))
    }

    @Test
    fun `the walk stops at depth 32 and at 32 storages`() {
        val deep = PlanBuilder().apply {
            add(industrialConveyor, "c")
            (1..20).forEach { add(woodBox, "a$it") }
            (1..19).forEach { add(industrialCombiner, "m$it") }
            wire("c", "Industrial Output", "a1", "Industrial In")
            (1..19).forEach {
                wire("a$it", "Industrial Out", "m$it", "Industrial In 1")
                wire("m$it", "Industrial Out", "a${it + 1}", "Industrial In")
            }
        }.build()
        val wide = PlanBuilder().apply {
            add(industrialConveyor, "c")
            add(industrialSplitter, "s")
            (1..31).forEach { add(woodBox, "b$it") }
            add(woodBox, "x")
            add(woodBox, "y")
            wire("c", "Industrial Output", "s", "Industrial In")
            wire("s", "Industrial Out 1", "b1", "Industrial In")
            (1..30).forEach { wire("b$it", "Industrial Out", "b${it + 1}", "Industrial In") }
            wire("s", "Industrial Out 2", "x", "Industrial In")
            wire("s", "Industrial Out 3", "y", "Industrial In")
        }.build()

        assertEquals((1..16).map { "a$it" to 128 }, walk(deep, "c", input = false))
        assertEquals(
            (1..31).map { "b$it" to 42 } + listOf("x" to 42, "y" to 42),
            walk(wide, "c", input = false),
        )
    }

    @Test
    fun `a pipe loop ends and follows the code`() {
        val plan = PlanBuilder().apply {
            add(industrialConveyor, "c")
            add(industrialCombiner, "m")
            add(industrialSplitter, "s")
            add(woodBox, "a")
            add(woodBox, "b")
            wire("c", "Industrial Output", "m", "Industrial In 1")
            wire("m", "Industrial Out", "s", "Industrial In")
            wire("s", "Industrial Out 1", "a", "Industrial In")
            wire("a", "Industrial Out", "b", "Industrial In")
            wire("s", "Industrial Out 2", "m", "Industrial In 2")
        }.build()

        assertEquals(listOf("a" to 42, "b" to 42), walk(plan, "c", input = false))
    }

    private companion object {
        /** `IndustrialConveyor.MaxStackSizePerMove`, which the conveyor passes (doc §11.4). */
        const val MAX_STACK_SIZE_PER_MOVE = 128
    }
}
