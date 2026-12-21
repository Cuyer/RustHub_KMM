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
import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind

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
    fun `the showcase shows power, water and industrial, all wired and working`() {
        // The plans screen's catalog: the io items, without the storage lists' containers.
        val io = catalog.filterKeys { it !in IndustrialParts.containers }

        val showcase = DemoPlans.showcasePlan(io, id = "show", nowMs = 42, name = "Base")

        assertEquals(11, showcase.elements.size)
        assertEquals(9, showcase.wires.size)
        val kinds = showcase.wires.mapTo(HashSet()) { it.kind }
        assertEquals(setOf(IoKind.ELECTRIC, IoKind.FLUID, IoKind.INDUSTRIAL), kinds)
        val readings = ReadElectricityPlanUseCase()(
            showcase,
            catalog,
            ElectricityRules.Default,
            storage = TestStorage.catalog,
        )
        assertEquals(emptyList(), readings.problems)
    }

    @Test
    fun `the stress plan is the same every time`() {
        assertEquals(plan, DemoPlans.stressPlan(catalog, id = "stress", nowMs = 42))
    }
}
