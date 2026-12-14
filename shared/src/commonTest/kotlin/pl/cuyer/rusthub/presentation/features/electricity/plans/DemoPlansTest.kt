package pl.cuyer.rusthub.presentation.features.electricity.plans

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.presentation.features.electricity.editor.PlanEdits
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DemoPlansTest {

    private val catalog = CatalogFixtures.all
    private val plan = DemoPlans.stressPlan(catalog, id = "stress", nowMs = 42)

    @Test
    fun `the stress plan has 100 elements and about 150 wires`() {
        assertEquals(100, plan.elements.size)
        assertTrue(plan.wires.size in 140..160, "${plan.wires.size} wires")
        assertEquals("stress", plan.id)
        assertEquals(42, plan.createdAtMs)
    }

    @Test
    fun `every stress wire passes the editor's connection check`() {
        for (wire in plan.wires) {
            val without = plan.copy(wires = plan.wires - wire)
            val from = PortRef(wire.fromElementId, wire.fromPort)
            val to = PortRef(wire.toElementId, wire.toPort)
            assertNull(PlanEdits.check(without, catalog, from, to), wire.toString())
        }
    }

    @Test
    fun `the stress plan reads without unknown elements`() {
        val readings = ReadElectricityPlanUseCase()(plan, catalog, ElectricityRules.Default)
        val broken = setOf(
            PlanProblemType.UNKNOWN_ELEMENT,
            PlanProblemType.UNKNOWN_PORT,
            PlanProblemType.INVALID_WIRE,
        )
        assertEquals(emptyList(), readings.problems.filter { it.type in broken })
    }

    @Test
    fun `the stress plan is the same every time`() {
        assertEquals(plan, DemoPlans.stressPlan(catalog, id = "stress", nowMs = 42))
    }
}
