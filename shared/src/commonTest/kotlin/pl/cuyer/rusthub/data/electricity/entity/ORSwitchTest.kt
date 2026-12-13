package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricOrswitch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.TestPulseSource
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.data.electricity.testFactory
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.12. */
class ORSwitchTest {

    @Test
    fun `an or switch passes the larger powered input`() {
        assertEquals(listOf("0 off", "30 on", "70 on", "70 on"), gateTable(electricOrswitch))
    }

    @Test
    fun `an or switch consumes nothing and logs no power events`() {
        assertPassive(electricOrswitch)
    }

    @Test
    fun `an or switch cuts a loop back into its main input`() {
        val pulse = TestPulseSource.component
        val plan = PlanBuilder().apply {
            add(pulse, "k")
            add(electricOrswitch, "or")
            add(electricalBranch, "b", ElementSettings(branchAmount = 1))
            add(genericConsumer, "c")
            wire("k", pulse.outputs.first().name, "or", "Input B")
            wire("or", "Power Out", "b", "Power In")
            wire("b", "Power Out", "or", "Input A")
            wire("b", "Branch Out", "c", "Power In")
        }.build()
        val sim = simOf(plan, factory = ::testFactory)

        sim.advanceSeconds(30.0)
        val held = sim.snapshot().wires.mapValues { it.value.amount }
        sim.advanceSeconds(30.5)

        assertEquals(10, held.getValue("w2"))
        assertEquals(9, held.getValue("w3"))
        assertEquals(0, sim.snapshot().wires.getValue("w2").amount)
    }
}
