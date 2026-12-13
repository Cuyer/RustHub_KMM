package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §2: the main power input of a kind is its first input named “Power”, else its first. */
class MainPowerInputTest {

    @Test
    fun `the main power input is the one named power`() {
        val plan = PlanBuilder().apply { add(CatalogFixtures.elevator, "e") }.build()

        assertEquals("Power In", simOf(plan).entity("e")!!.mainPowerInput()?.name)
    }

    @Test
    fun `without a power input the first input of the kind is main`() {
        val plan = PlanBuilder().apply { add(CatalogFixtures.electricAndswitch, "g") }.build()

        assertEquals("Input A", simOf(plan).entity("g")!!.mainPowerInput()?.name)
    }

    @Test
    fun `a battery counts a consumer powered through a later input`() {
        val plan = PlanBuilder().apply {
            add(
                CatalogFixtures.electricBatteryRechargableSmall,
                "b",
                ElementSettings(startLevelPercent = 50),
            )
            add(CatalogFixtures.elevator, "e")
            wire("b", "Power Output", "e", "Power In")
        }.build()
        val sim = simOf(plan)

        sim.advanceSeconds(10.5)

        assertEquals(12_000 - 5 * 9, sim.snapshot().elements.getValue("b").stored)
    }
}
