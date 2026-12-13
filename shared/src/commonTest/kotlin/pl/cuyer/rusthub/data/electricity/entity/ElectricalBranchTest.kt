package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricalBranch
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.7. */
class ElectricalBranchTest {

    /** 100 rW into a branch set to [amount]: what Power Out and Branch Out carry. */
    private fun split(amount: Int?): Pair<Int, Int> {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(electricalBranch, "b", ElementSettings(branchAmount = amount))
            add(genericConsumer, "main")
            add(genericConsumer, "side")
            wire("s", "Power Output 1", "b", "Power In")
            wire("b", "Power Out", "main", "Power In")
            wire("b", "Branch Out", "side", "Power In")
        }.build()
        val sim = simOf(plan)
        sim.advanceSeconds(3.0)
        val wires = sim.snapshot().wires
        return wires.getValue("w2").amount to wires.getValue("w3").amount
    }

    @Test
    fun `a branch sends its amount to the branch output and the rest on`() {
        assertEquals(70 to 30, split(30))
    }

    @Test
    fun `a branch takes nothing for itself`() {
        val (main, branch) = split(45)

        assertEquals(100, main + branch)
    }

    @Test
    fun `a branch defaults to two`() {
        assertEquals(98 to 2, split(null))
    }

    @Test
    fun `clamps out of range branch amount`() {
        assertEquals(99 to 1, split(0))
        assertEquals(0 to 100, split(150))
    }
}
