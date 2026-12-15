package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.sourceToConsumer
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadElectricityPlanUseCaseTest {

    private val read = ReadElectricityPlanUseCase()
    private val rules = ElectricityRules.Default

    @Test
    fun `a healthy circuit reads powered with no problems`() {
        val plan = sourceToConsumer(CatalogFixtures.genericSource)

        val readings = read(plan, CatalogFixtures.all, rules)

        assertEquals(emptyList(), readings.problems)
        assertTrue(readings.snapshot.elements.getValue("c").powered)
    }

    @Test
    fun `an unwired consumer reads INPUT_UNCONNECTED`() {
        val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()

        val readings = read(plan, CatalogFixtures.all, rules)

        assertEquals(
            listOf(PlanProblem(PlanProblemType.INPUT_UNCONNECTED, elementId = "c")),
            readings.problems,
        )
    }

    @Test
    fun `the plan is read at its start time`() {
        val plan = sourceToConsumer(CatalogFixtures.electricSolarpanelLarge, startHour = 0.0)

        val readings = read(plan, CatalogFixtures.all, rules)

        // 10 game-seconds (a solar panel's first sun reading) is 8 game-minutes: midnight, not
        // noon.
        assertTrue(readings.snapshot.hourOfDay < 0.2, "${readings.snapshot.hourOfDay}")
        assertEquals(PlanProblemType.UNDERPOWERED, readings.problems.single().type)
    }

    @Test
    fun `a solar panel reads its output at noon`() {
        val plan = sourceToConsumer(CatalogFixtures.electricSolarpanelLarge, startHour = 12.0)

        val readings = read(plan, CatalogFixtures.all, rules)

        assertEquals(20, readings.snapshot.elements.getValue("s").output)
        assertTrue(readings.snapshot.elements.getValue("c").powered)
    }

    @Test
    fun `an element missing from the catalog is UNKNOWN_ELEMENT and has no reading`() {
        val plan = PlanBuilder().apply { add(CatalogFixtures.genericConsumer, "c") }.build()
            .let { it.copy(elements = it.elements + PlacedElement("x", "gone.item", 0f, 0f)) }

        val readings = read(plan, CatalogFixtures.all, rules)

        assertTrue(
            PlanProblem(PlanProblemType.UNKNOWN_ELEMENT, elementId = "x") in readings.problems,
        )
        assertNull(readings.snapshot.elements["x"])
    }
}
