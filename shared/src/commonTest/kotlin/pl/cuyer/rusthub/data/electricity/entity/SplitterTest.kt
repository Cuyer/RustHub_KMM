package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableMedium
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricGeneratorSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricSplitter
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElementSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Doc §7.6. */
class SplitterTest {

    /** [source] into a splitter with consumers on [outputs]: what each output's consumer gets. */
    private fun shares(
        source: ElectricityComponent,
        vararg outputs: Int,
        settings: ElementSettings = ElementSettings(),
    ): List<Int?> {
        val plan = PlanBuilder().apply {
            add(source, "s", settings)
            add(electricSplitter, "sp")
            wire("s", source.outputs.first().name, "sp", "Power In")
            outputs.forEach { n ->
                add(genericConsumer, "c$n")
                wire("sp", "Power Out $n", "c$n", "Power In")
            }
        }.build()
        val sim = simOf(plan)
        sim.advanceSeconds(3.0)
        return (1..3).map { n -> sim.snapshot().elements["c$n"]?.input }
    }

    @Test
    fun `a splitter divides power evenly between connected outputs`() {
        assertEquals(listOf(34, 33, 33), shares(electricGeneratorSmall, 1, 2, 3))
    }

    @Test
    fun `a splitter gives the remainder to its first outputs`() {
        val full = ElementSettings(startLevelPercent = 100)

        assertEquals(
            listOf(17, 17, 16),
            shares(electricBatteryRechargableMedium, 1, 2, 3, settings = full),
        )
    }

    @Test
    fun `an unconnected splitter output gets nothing and the rest share`() {
        assertEquals(listOf(50, null, 50), shares(electricGeneratorSmall, 1, 3))
    }

    @Test
    fun `a splitter is a root entity`() {
        val plan = PlanBuilder().apply { add(electricSplitter, "sp") }.build()
        val sp = simOf(plan).entity("sp")!!

        assertTrue(sp.isRootEntity())
        assertEquals(0, sp.consumptionAmount())
    }
}
