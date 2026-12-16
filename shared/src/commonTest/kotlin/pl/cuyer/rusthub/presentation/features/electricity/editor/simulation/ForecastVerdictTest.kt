package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricBatteryRechargableLarge
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.genericConsumer
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterBarrel
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterCatcherSmall
import pl.cuyer.rusthub.data.electricity.CatalogFixtures.waterpump
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.StorageForecast
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.StoreKind.BATTERY
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.StoreKind.WATER
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The verdict names the most urgent store (plan ruling 10). */
class ForecastVerdictTest {

    private fun store(
        id: String,
        min: Int,
        minAt: Double,
        emptyAt: Double? = null,
    ) = StorageForecast(id, min, minAt, emptyAt, fullAtSeconds = null)

    private val kinds = mapOf("b1" to BATTERY, "b2" to BATTERY, "w" to WATER)

    @Test
    fun `the first store to run out is the verdict`() {
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(
                store("b1", min = 0, minAt = 500.0, emptyAt = 500.0),
                store("w", min = 0, minAt = 300.0, emptyAt = 300.0),
                store("b2", min = 10, minAt = 100.0),
            ),
        )

        assertEquals(ForecastVerdict.RunsOut("w", WATER, 300.0), forecastVerdict(forecast, kinds))
    }

    @Test
    fun `without an empty store the lowest minimum is the verdict, earliest on a tie`() {
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(
                store("b1", min = 20, minAt = 400.0),
                store("w", min = 30, minAt = 100.0),
                store("b2", min = 20, minAt = 300.0),
            ),
        )

        assertEquals(
            ForecastVerdict.Lasts("b2", BATTERY, minPercent = 20, atSeconds = 300.0),
            forecastVerdict(forecast, kinds),
        )
    }

    @Test
    fun `a store empty at the forecast's start runs out then, not lasts the day`() {
        // A battery at 0 % that only charges: its lowest is now, and no EMPTY event follows.
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(
                store("b1", min = 0, minAt = 43_200.0),
                store("b2", min = 40, minAt = 50_000.0),
            ),
        )

        assertEquals(
            ForecastVerdict.RunsOut("b1", BATTERY, 43_200.0),
            forecastVerdict(forecast, kinds),
        )
    }

    @Test
    fun `a store empty now comes before one that runs out later`() {
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(
                store("b1", min = 0, minAt = 600.0, emptyAt = 600.0),
                store("w", min = 0, minAt = 0.0),
            ),
        )

        assertEquals(ForecastVerdict.RunsOut("w", WATER, 0.0), forecastVerdict(forecast, kinds))
    }

    @Test
    fun `a store empty now that empties again later runs out now`() {
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(store("b1", min = 0, minAt = 0.0, emptyAt = 30_000.0)),
        )

        assertEquals(ForecastVerdict.RunsOut("b1", BATTERY, 0.0), forecastVerdict(forecast, kinds))
    }

    @Test
    fun `no store gives no verdict`() {
        assertNull(forecastVerdict(ForecastResult(emptyList(), emptyList()), kinds))
        val pumpOnly = ForecastResult(emptyList(), listOf(store("pump", min = 0, minAt = 10.0)))
        assertNull(forecastVerdict(pumpOnly, kinds))
    }

    @Test
    fun `a container with fluid ports is water, anything else with a level a battery`() {
        val plan = PlanBuilder().apply {
            add(electricBatteryRechargableLarge, "battery")
            add(waterBarrel, "barrel")
            add(waterCatcherSmall, "catcher")
            add(waterpump, "pump")
            add(genericConsumer, "c")
        }.build()

        assertEquals(
            mapOf("battery" to BATTERY, "barrel" to WATER, "catcher" to WATER),
            storeKinds(plan, CatalogFixtures.all),
        )
    }
}
