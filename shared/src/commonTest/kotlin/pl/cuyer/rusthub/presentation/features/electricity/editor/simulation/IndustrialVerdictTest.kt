package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.LimitForecast
import pl.cuyer.rusthub.domain.model.electricity.OvenOut
import pl.cuyer.rusthub.domain.model.electricity.StorageForecast
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IndustrialVerdictTest {

    private fun store(id: String, empty: Double? = null, full: Double? = null) =
        StorageForecast(id, minPercent = 0, minAtSeconds = 0.0, emptyAtSeconds = empty,
            fullAtSeconds = full)

    @Test
    fun `the industrial verdict names the earliest container or limit when no store has one`() {
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(store("box", empty = 1200.0), store("furnace", full = 900.0)),
            limits = listOf(LimitForecast("cv", "furnace", 0, 180.0)),
        )
        val containers = setOf("box", "furnace")

        assertEquals(
            ForecastVerdict.LimitReached("furnace", 180.0, conveyorId = "cv", filterIndex = 0),
            industrialVerdict(forecast, containers),
        )
        assertEquals(
            ForecastVerdict.Fills("furnace", StoreKind.CONTAINER, 900.0),
            industrialVerdict(forecast.copy(limits = emptyList()), containers),
        )
        assertEquals(
            ForecastVerdict.RunsOut("box", StoreKind.CONTAINER, 1200.0),
            industrialVerdict(forecast.copy(limits = emptyList()), setOf("box")),
        )
        assertNull(industrialVerdict(forecast.copy(limits = emptyList()), emptySet()))
    }

    @Test
    fun `a furnace that goes out comes before a box that empties earlier`() {
        val furnace = StorageForecast("f", 0, 0.0, null, null, OvenOut(4000.0, full = false))
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(store("box", empty = 600.0), furnace),
        )

        assertEquals(
            ForecastVerdict.GoesOut("f", 4000.0, full = false),
            industrialVerdict(forecast, setOf("box", "f")),
        )
    }

    @Test
    fun `a battery that lasts gives way to a box that runs empty, one that runs out does not`() {
        val battery = StorageForecast("b", 40, 600.0, emptyAtSeconds = null, fullAtSeconds = null)
        val forecast = ForecastResult(
            samples = emptyList(),
            storages = listOf(battery, store("box", empty = 1200.0)),
        )
        val kinds = mapOf("b" to StoreKind.BATTERY)

        assertEquals(
            ForecastVerdict.RunsOut("box", StoreKind.CONTAINER, 1200.0),
            planVerdict(forecast, kinds, setOf("box")),
        )
        val drained = forecast.copy(
            storages = listOf(battery.copy(minPercent = 0, minAtSeconds = 1500.0), store("box")),
        )
        assertEquals(
            ForecastVerdict.RunsOut("b", StoreKind.BATTERY, 1500.0),
            planVerdict(drained, kinds, setOf("box")),
        )
        assertEquals(
            ForecastVerdict.Lasts("b", StoreKind.BATTERY, 40, 600.0),
            planVerdict(
                forecast.copy(storages = listOf(battery, store("box"))),
                kinds,
                setOf("box"),
            ),
        )
    }
}
