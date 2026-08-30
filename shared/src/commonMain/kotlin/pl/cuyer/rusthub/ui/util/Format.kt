package pl.cuyer.rusthub.ui.util

import kotlin.math.roundToInt

/** "%.1f" replacement — String.format is JVM-only. */
fun Double.format1(): String {
    val scaled = (this * 10).roundToInt()
    val sign = if (scaled < 0) "-" else ""
    val abs = kotlin.math.abs(scaled)
    return "$sign${abs / 10}.${abs % 10}"
}
fun Float.format1(): String = toDouble().format1()
