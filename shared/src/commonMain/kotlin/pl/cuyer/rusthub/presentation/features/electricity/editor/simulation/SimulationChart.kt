package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.electricity.LevelSample

/** A chart point: in-game hours from now (negative in the past) and a percent. */
@Immutable
data class ChartPoint(val hoursFromNow: Float, val percent: Int)

/** One total: what was, solid, and what the forecast says comes, dashed. */
@Immutable
data class ChartLine(
    val past: ImmutableList<ChartPoint>,
    val forecast: ImmutableList<ChartPoint>,
)

/** All batteries' charge and all water containers' content, each over its capacity. */
@Immutable
data class SimulationChart(val battery: ChartLine?, val water: ChartLine?)

/** How far the chart looks back and ahead, in in-game hours. */
const val CHART_WINDOW_HOURS = 12.0

/**
 * The chart around [nowSeconds]: [past] samples from the last [CHART_WINDOW_HOURS] and
 * [forecast] samples from the next, placed by [elapsedHours] (in-game hours since the start
 * for game seconds). The forecast line starts at the past's last point, so the two meet. Null
 * when the plan has neither batteries nor water containers.
 */
fun simulationChart(
    past: List<LevelSample>,
    forecast: List<LevelSample>,
    nowSeconds: Double,
    elapsedHours: (Double) -> Double,
): SimulationChart? {
    val now = elapsedHours(nowSeconds)
    fun line(percentOf: (LevelSample) -> Int?): ChartLine? {
        fun points(samples: List<LevelSample>, keep: (Double) -> Boolean) =
            samples.mapNotNull { sample ->
                val hours = elapsedHours(sample.gameSeconds) - now
                val percent = percentOf(sample)
                if (percent == null || !keep(hours)) null else ChartPoint(hours.toFloat(), percent)
            }
        val before = points(past) { it in -CHART_WINDOW_HOURS..0.0 }
        val after = points(forecast) { it > 0.0 && it <= CHART_WINDOW_HOURS }
        if (before.isEmpty() && after.isEmpty()) return null
        return ChartLine(
            past = before.toImmutableList(),
            forecast = (listOfNotNull(before.lastOrNull()) + after).toImmutableList(),
        )
    }
    val battery = line { it.batteryPercent }
    val water = line { it.waterPercent }
    return if (battery == null && water == null) null else SimulationChart(battery, water)
}
