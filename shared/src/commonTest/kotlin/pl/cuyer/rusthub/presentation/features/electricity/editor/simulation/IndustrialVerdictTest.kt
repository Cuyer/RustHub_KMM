package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.domain.model.electricity.ForecastResult
import pl.cuyer.rusthub.domain.model.electricity.LimitForecast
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
}
