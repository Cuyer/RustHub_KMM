package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastVerdict
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.StoreKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SimulationPanelTextTest {

    private val night = PlanTotals(
        generatedRw = 0,
        usedRw = 13,
        batteryPercent = 64,
        batteryTrend = -1,
    )

    @Test
    fun `the capsule shows the balance, battery and short verdict`() {
        val runsOut = capsuleSummary(
            totals = night,
            verdict = ForecastVerdict.RunsOut("b", StoreKind.BATTERY, atSeconds = 900.0),
            verdictHour = 3.0 + 10 / 60.0,
        )

        assertEquals(CapsuleSummary("−13 rW", "▼ 64%", ShortVerdict.RunsOut("03:10")), runsOut)

        val lasts = capsuleSummary(
            totals = night.copy(generatedRw = 20, usedRw = 5, batteryTrend = 1),
            verdict = ForecastVerdict.Lasts("b", StoreKind.BATTERY, 12, atSeconds = 600.0),
            verdictHour = 6.0,
        )

        assertEquals(CapsuleSummary("+15 rW", "▲ 64%", ShortVerdict.Lasts), lasts)
    }

    @Test
    fun `without a verdict the capsule shows no verdict`() {
        val summary = capsuleSummary(
            totals = PlanTotals(generatedRw = 5, usedRw = 5),
            verdict = null,
            verdictHour = null,
        )

        assertEquals(CapsuleSummary("0 rW", null, null), summary)
        assertNull(
            capsuleSummary(
                totals = night,
                verdict = ForecastVerdict.RunsOut("b", StoreKind.BATTERY, atSeconds = 900.0),
                verdictHour = null,
            ).verdict,
        )
    }
}
