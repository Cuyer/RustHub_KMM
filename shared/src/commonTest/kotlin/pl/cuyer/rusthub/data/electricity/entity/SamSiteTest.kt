package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.samsite
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerAction
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.32. */
class SamSiteTest {

    @Test
    fun `a sam site passes power on and reports a target`() {
        val plan = PlanBuilder().apply {
            add(electricGeneratorSmall, "s")
            add(samsite, "m")
            add(genericConsumer, "target")
            add(genericConsumer, "low")
            add(genericConsumer, "none")
            add(genericConsumer, "pass")
            wire("s", "Power Output 1", "m", "Power In")
            wire("m", "Has Target", "target", "Power In")
            wire("m", "Low Ammo", "low", "Power In")
            wire("m", "No Ammo", "none", "Power In")
            wire("m", "Passthrough", "pass", "Power In")
        }.build()
        val sim = simOf(plan)
        sim.advanceSeconds(2.0)
        val passed = sim.inputOf("pass")

        sim.act(PlayerAction.Toggle("m"))
        val seen = sim.inputAfter(0.5, "target")
        sim.act(PlayerAction.Toggle("m"))
        val lost = sim.inputAfter(0.5, "target")

        assertEquals(75, passed)
        assertEquals(1, seen)
        assertEquals(0, lost)
        assertEquals(0 to 0, sim.inputOf("low") to sim.inputOf("none"))
    }
}
