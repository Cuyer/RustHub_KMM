package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import pl.cuyer.rusthub.domain.model.electricity.SimulationSpeed
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ForecastVerdict
import pl.cuyer.rusthub.ui.feature.electricity.editor.formatBattery
import pl.cuyer.rusthub.ui.feature.electricity.editor.formatClock

// The simulation panel's short texts; pure, tested in commonTest. Units stay untranslated, as
// on the board and the summary strip.

/** What the collapsed panel shows besides the clock and the speed. */
@Immutable
data class CapsuleSummary(
    /** The power balance, generated less used: "−13 rW". */
    val balance: String,
    /** The batteries' level and trend, "▼ 64%", or null without a battery. */
    val battery: String?,
    val verdict: ShortVerdict?,
)

/** The verdict in a word or two: when the store runs out, or that it lasts the day. */
@Immutable
sealed interface ShortVerdict {
    @Immutable
    data class RunsOut(val time: String) : ShortVerdict

    @Immutable
    data object Lasts : ShortVerdict

    /** An industrial moment: a container fills or a filter reaches its Max. */
    @Immutable
    data class At(val time: String) : ShortVerdict
}

/** "+15 rW", "−13 rW" or "0 rW": what the plan makes less what it uses. */
fun formatBalance(totals: PlanTotals): String {
    val balance = totals.generatedRw - totals.usedRw
    return when {
        balance > 0 -> "+$balance rW"
        balance < 0 -> "−${-balance} rW"
        else -> "0 rW"
    }
}

/**
 * The capsule's balance, battery and short verdict. A verdict whose hour is not known yet
 * shows nothing rather than a wrong time.
 */
fun capsuleSummary(
    totals: PlanTotals,
    verdict: ForecastVerdict?,
    verdictHour: Double?,
): CapsuleSummary = CapsuleSummary(
    balance = formatBalance(totals),
    battery = formatBattery(totals),
    verdict = when {
        verdict == null || verdictHour == null -> null
        verdict is ForecastVerdict.RunsOut -> ShortVerdict.RunsOut(formatClock(verdictHour))
        verdict is ForecastVerdict.Fills || verdict is ForecastVerdict.LimitReached ||
            verdict is ForecastVerdict.GoesOut ->
            ShortVerdict.At(formatClock(verdictHour))
        else -> ShortVerdict.Lasts
    },
)

/** A speed as its control shows it; a unit, so untranslated. */
fun speedLabel(speed: SimulationSpeed): String = when (speed) {
    SimulationSpeed.X1 -> "1×"
    SimulationSpeed.X10 -> "10×"
    SimulationSpeed.X60 -> "60×"
    SimulationSpeed.HOUR_PER_SECOND -> "1 h/s"
}
