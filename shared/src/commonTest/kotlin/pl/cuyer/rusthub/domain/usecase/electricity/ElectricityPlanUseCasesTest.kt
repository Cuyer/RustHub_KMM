package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.model.electricity.Wire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElectricityPlanUseCasesTest {
    private val plans = FakePlanDataSource()
    private val clock = FixedClock(5_000)
    private val ids = listOf("id-1", "id-2").iterator()
    private val newId: () -> String = { ids.next() }

    private val stored = ElectricityPlan(id = "p", name = "Base", createdAtMs = 1, updatedAtMs = 1)

    @Test
    fun `create makes an empty plan with a fresh id and the clock's time`() = runBlocking {
        val created = CreateElectricityPlanUseCase(plans, clock, newId)(" My  base ")

        val expected = ElectricityPlan(
            id = "id-1",
            name = "My base",
            createdAtMs = 5_000,
            updatedAtMs = 5_000,
        )
        assertEquals(expected, created)
        assertEquals(PlanDecodeResult.Decoded(expected) to false, plans.plans["id-1"])
    }

    @Test
    fun `create reports null when the plan was not stored`() = runBlocking {
        val occupant = stored.copy(id = "id-1")
        plans.insert(occupant, imported = false)

        assertNull(CreateElectricityPlanUseCase(plans, clock, newId)("Base"))
        assertEquals(occupant, plans.stored("id-1"))
    }

    @Test
    fun `create refuses a blank name`() = runBlocking {
        assertNull(CreateElectricityPlanUseCase(plans, clock, newId)("  "))
        assertTrue(plans.plans.isEmpty())
    }

    @Test
    fun `a save with no redirect updates the plan as before`() = runBlocking {
        plans.insert(stored, imported = false)
        val guard = ElectricityPlanEditGuard()
        guard.open("p")

        val saved = SaveElectricityPlanUseCase(plans, clock, guard, { "$it (conflict)" })(stored)

        assertEquals(PlanWriteResult.SAVED, saved)
        assertEquals(listOf(stored.copy(updatedAtMs = 5_000)), plans.updateCalls)
        assertEquals(setOf("p"), plans.plans.keys)
    }

    @Test
    fun `save stamps the time and keeps the rest`() = runBlocking {
        plans.insert(stored, imported = false)
        val edited = stored.copy(
            elements = listOf(PlacedElement("e1", "electric.andswitch", 0f, 0f)),
        )

        assertEquals(PlanWriteResult.SAVED, SaveElectricityPlanUseCase(plans, clock)(edited))
        assertEquals(edited.copy(updatedAtMs = 5_000), plans.stored("p"))
    }

    @Test
    fun `save of a deleted plan reports it gone`() = runBlocking {
        plans.insert(stored, imported = false)
        plans.delete("p")

        assertEquals(PlanWriteResult.GONE, SaveElectricityPlanUseCase(plans, clock)(stored))
        assertTrue(plans.plans.isEmpty())
    }

    @Test
    fun `rename changes the name inside the stored plan`() = runBlocking {
        plans.insert(stored, imported = false)

        val result = RenameElectricityPlanUseCase(plans, clock)("p", "  New ")

        assertEquals(PlanWriteResult.SAVED, result)
        assertEquals(stored.copy(name = "New", updatedAtMs = 5_000), plans.stored("p"))
    }

    @Test
    fun `rename refuses a blank name`() = runBlocking {
        plans.insert(stored, imported = false)

        assertEquals(PlanWriteResult.REFUSED, RenameElectricityPlanUseCase(plans, clock)("p", " "))
        assertEquals(stored, plans.stored("p"))
    }

    @Test
    fun `rename of a deleted plan reports it gone`() = runBlocking {
        assertEquals(PlanWriteResult.GONE, RenameElectricityPlanUseCase(plans, clock)("p", "New"))
    }

    @Test
    fun `rename of a plan this app cannot read is refused`() = runBlocking {
        plans.plans["p"] = PlanDecodeResult.NewerSchema(2) to false

        val result = RenameElectricityPlanUseCase(plans, clock)("p", "New")

        assertEquals(PlanWriteResult.REFUSED, result)
        assertEquals(PlanDecodeResult.NewerSchema(2) to false, plans.plans["p"])
    }

    @Test
    fun `duplicate copies the plan under a new id as the player's own`() = runBlocking {
        val source = stored.copy(
            elements = listOf(PlacedElement("e1", "electric.andswitch", 1f, 2f)),
            wires = listOf(Wire("w1", "e1", "Power Out", "e2", "Power In", IoKind.ELECTRIC)),
        )
        plans.insert(source, imported = true)

        val copy = DuplicateElectricityPlanUseCase(plans, clock, newId)("p", "Copy")

        val expected = source.copy(
            id = "id-1",
            name = "Copy",
            createdAtMs = 5_000,
            updatedAtMs = 5_000,
        )
        assertEquals(expected, copy)
        assertEquals(PlanDecodeResult.Decoded(expected) to false, plans.plans["id-1"])
        assertEquals(PlanDecodeResult.Decoded(source) to true, plans.plans["p"])
    }

    @Test
    fun `duplicate reports null when the copy was not stored`() = runBlocking {
        plans.insert(stored, imported = false)
        plans.insert(stored.copy(id = "id-1"), imported = false)

        assertNull(DuplicateElectricityPlanUseCase(plans, clock, newId)("p", "Copy"))
    }

    @Test
    fun `duplicate of an unknown plan is null`() = runBlocking {
        assertNull(DuplicateElectricityPlanUseCase(plans, clock, newId)("nope", "Copy"))
        assertTrue(plans.plans.isEmpty())
    }
}
