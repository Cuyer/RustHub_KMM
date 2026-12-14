package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.PlanTotals
import kotlin.math.floor
import kotlin.math.roundToInt

// The summary strip's texts; pure, tested in commonTest. Units stay untranslated, as on the
// board (NodeValues.kt).

private const val MINUTES_PER_HOUR = 60
private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

/** Absorbs the binary error of a picked minute stored as `hour + minute / 60.0`. */
private const val MINUTE_EPSILON = 1e-6

/** "HH:MM" on a 24-hour clock; a part-minute rounds down, as a clock shows it. */
fun formatClock(hour: Double): String {
    val (hours, minutes) = clockParts(hour)
    return "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}"
}

/** The hour and minute [formatClock] shows, for the start-time picker. */
fun clockParts(hour: Double): Pair<Int, Int> {
    val minutes = floor(hour * MINUTES_PER_HOUR + MINUTE_EPSILON).toInt().mod(MINUTES_PER_DAY)
    return minutes / MINUTES_PER_HOUR to minutes % MINUTES_PER_HOUR
}

/** The start hour a picked [hours] and [minutes] stand for. */
fun startHourOf(hours: Int, minutes: Int): Double = hours + minutes / MINUTES_PER_HOUR.toDouble()

/** "+generated / −used rW". */
fun formatPower(totals: PlanTotals): String = "+${totals.generatedRw} / −${totals.usedRw} rW"

/** "+in / −out ml/min", or null when nothing makes or uses water. */
fun formatWater(totals: PlanTotals): String? {
    if (totals.waterInPerSecond == 0.0 && totals.waterOutPerSecond == 0.0) return null
    val made = (totals.waterInPerSecond * MINUTES_PER_HOUR).roundToInt()
    val used = (totals.waterOutPerSecond * MINUTES_PER_HOUR).roundToInt()
    return "+$made / −$used ml/min"
}

/** The batteries' level with ▲ while they charge and ▼ while they drain; null without any. */
fun formatBattery(totals: PlanTotals): String? {
    val percent = totals.batteryPercent ?: return null
    return when {
        totals.batteryTrend > 0 -> "▲ $percent%"
        totals.batteryTrend < 0 -> "▼ $percent%"
        else -> "$percent%"
    }
}
