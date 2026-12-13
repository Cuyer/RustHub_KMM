package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricCabletunnel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.10. */
class CableTunnelTest {

    /** [first] into Tunnel 1, [second] into Tunnel 2: what each channel's consumer gets. */
    private fun channels(first: ElectricityComponent, second: ElectricityComponent): List<Int> {
        val full = ElementSettings(startLevelPercent = 100)
        val plan = PlanBuilder().apply {
            add(first, "s1", full)
            add(second, "s2", full)
            add(electricCabletunnel, "t")
            add(genericConsumer, "c1")
            add(genericConsumer, "c2")
            wire("s1", first.outputs.first().name, "t", "Tunnel 1 In")
            wire("s2", second.outputs.first().name, "t", "Tunnel 2 In")
            wire("t", "Tunnel 1 Out", "c1", "Power In")
            wire("t", "Tunnel 2 Out", "c2", "Power In")
        }.build()
        val sim = simOf(plan)
        sim.advanceSeconds(5.0)
        return listOf("c1", "c2").map { sim.snapshot().elements.getValue(it).input }
    }

    @Test
    fun `a cable tunnel carries each channel to its own output in full`() {
        assertEquals(
            listOf(100, 15),
            channels(electricGeneratorSmall, electricBatteryRechargableSmall),
        )
    }

    @Test
    fun `a channel that brings the amount the tunnel already holds is not recorded`() {
        assertEquals(listOf(100, 0), channels(electricGeneratorSmall, electricGeneratorSmall))
    }
}
