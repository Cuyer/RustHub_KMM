package pl.cuyer.rusthub.ui.feature.electricity.editor.simulation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_simulation_chart
import pl.cuyer.rusthub.electricity_simulation_forecasting
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.CHART_WINDOW_HOURS
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ChartLine
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ChartPoint
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.SimulationChart
import pl.cuyer.rusthub.ui.feature.electricity.editor.BoardPalette
import pl.cuyer.rusthub.ui.theme.spacing

/**
 * The batteries' and water's level from 12 game hours ago to 12 hours ahead, around a "now"
 * line, 0–100 % (plan ruling 11): the past solid, the forecast dashed, in the board's power
 * yellow and water blue on the board's own dark ground, so the colours hold in both themes.
 * The paths are built once per chart; drawing allocates nothing.
 */
@Composable
internal fun SimulationChartCanvas(
    chart: SimulationChart,
    forecasting: Boolean,
    modifier: Modifier = Modifier,
) {
    val description = stringResource(SharedRes.strings.electricity_simulation_chart)
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(BoardPalette.Background)
            .semantics { contentDescription = description },
    ) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = spacing.xsmall)
                .drawWithCache {
                    fun x(hours: Float): Float =
                        ((hours + CHART_WINDOW_HOURS) / (2 * CHART_WINDOW_HOURS)).toFloat() *
                            size.width

                    fun y(percent: Int): Float = size.height * (1f - percent / 100f)

                    fun path(points: List<ChartPoint>): Path? {
                        if (points.size < 2) return null
                        return Path().apply {
                            moveTo(x(points.first().hoursFromNow), y(points.first().percent))
                            points.drop(1).forEach { lineTo(x(it.hoursFromNow), y(it.percent)) }
                        }
                    }

                    class Line(val past: Path?, val forecast: Path?, val color: Color)

                    fun line(line: ChartLine?, color: Color): Line? =
                        line?.let { Line(path(it.past), path(it.forecast), color) }

                    val lines = listOfNotNull(
                        line(chart.water, BoardPalette.Pipe),
                        line(chart.battery, BoardPalette.PillText),
                    )
                    val width = 2.dp.toPx()
                    val solid = Stroke(width = width)
                    val dashed = Stroke(
                        width = width,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx()),
                        ),
                    )
                    val nowX = x(0f)
                    val gridWidth = 1.dp.toPx()
                    onDrawBehind {
                        GRID_PERCENTS.forEach { percent ->
                            drawLine(
                                color = BoardPalette.GridDot,
                                start = Offset(0f, y(percent)),
                                end = Offset(size.width, y(percent)),
                                strokeWidth = gridWidth,
                            )
                        }
                        drawLine(
                            color = BoardPalette.Muted,
                            start = Offset(nowX, 0f),
                            end = Offset(nowX, size.height),
                            strokeWidth = gridWidth,
                        )
                        lines.forEach { line ->
                            line.past?.let { drawPath(it, line.color, style = solid) }
                            line.forecast?.let { drawPath(it, line.color, style = dashed) }
                        }
                    }
                },
        )
        if (forecasting) {
            // Over the forecast's half, right of "now".
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .align(Alignment.CenterEnd),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(SharedRes.strings.electricity_simulation_forecasting),
                    style = MaterialTheme.typography.labelSmall,
                    color = BoardPalette.Label,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = spacing.small),
                )
            }
        }
    }
}

/** The chart's grid lines, in percent; a constant, so drawing allocates nothing. */
private val GRID_PERCENTS = intArrayOf(0, 50, 100)
