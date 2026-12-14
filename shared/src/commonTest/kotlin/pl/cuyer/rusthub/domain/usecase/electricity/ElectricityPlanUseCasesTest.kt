package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanDecodeResult
import pl.cuyer.rusthub.domain.model.electricity.Wire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
    fun `create refuses a blank name`() = runBlocking {
        assertNull(CreateElectricityPlanUseCase(plans, clock, newId)("  "))
        assertTrue(plans.plans.isEmpty())
    }

    @Test
    fun `save stamps the time and keeps the rest`() = runBlocking {
        plans.insert(stored, imported = false)
        val edited = stored.copy(
            elements = listOf(PlacedElement("e1", "electric.andswitch", 0f, 0f)),
        )

        assertTrue(SaveElectricityPlanUseCase(plans, clock)(edited))
        assertEquals(edited.copy(updatedAtMs = 5_000), plans.stored("p"))
    }

    @Test
    fun `save of a deleted plan reports false`() = runBlocking {
        plans.insert(stored, imported = false)
        plans.delete("p")

        assertFalse(SaveElectricityPlanUseCase(plans, clock)(stored))
        assertTrue(plans.plans.isEmpty())
    }

    @Test
    fun `rename changes the name inside the stored plan`() = runBlocking {
        plans.insert(stored, imported = false)

        assertTrue(RenameElectricityPlanUseCase(plans, clock)("p", "  New "))
        assertEquals(stored.copy(name = "New", updatedAtMs = 5_000), plans.stored("p"))
    }

    @Test
    fun `rename refuses a blank name`() = runBlocking {
        plans.insert(stored, imported = false)

        assertFalse(RenameElectricityPlanUseCase(plans, clock)("p", " "))
        assertEquals(stored, plans.stored("p"))
    }

    @Test
    fun `rename of a plan this app cannot read reports false`() = runBlocking {
        plans.plans["p"] = PlanDecodeResult.NewerSchema(2) to false

        assertFalse(RenameElectricityPlanUseCase(plans, clock)("p", "New"))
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
    fun `duplicate of an unknown plan is null`() = runBlocking {
        assertNull(DuplicateElectricityPlanUseCase(plans, clock, newId)("nope", "Copy"))
        assertTrue(plans.plans.isEmpty())
    }
}
