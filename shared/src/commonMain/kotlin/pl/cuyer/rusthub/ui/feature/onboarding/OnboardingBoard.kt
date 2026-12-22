package pl.cuyer.rusthub.ui.feature.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValue
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.ImageResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.onboarding_auto_turret
import pl.cuyer.rusthub.onboarding_battery
import pl.cuyer.rusthub.onboarding_ceiling_light
import pl.cuyer.rusthub.onboarding_conveyor
import pl.cuyer.rusthub.onboarding_furnace
import pl.cuyer.rusthub.onboarding_solar_panel
import pl.cuyer.rusthub.onboarding_splitter
import pl.cuyer.rusthub.onboarding_wood_box
import pl.cuyer.rusthub.ui.feature.electricity.editor.BoardColors
import pl.cuyer.rusthub.ui.feature.electricity.editor.BoardPalette
import pl.cuyer.rusthub.ui.feature.electricity.editor.GlowTint
import pl.cuyer.rusthub.ui.feature.electricity.editor.boardColors
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A plan as the electricity board draws it, with the parts of the app's own sample plan: the sun
 * charges a battery, a splitter feeds the light, the turret and the conveyor, and the conveyor
 * only moves ore from the box to the furnace.
 *
 * The dots cover the whole page; the parts keep to its middle [contentWidth]. The current runs
 * while [isRunning], which is while the page is the one in front.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ElectricityPicture(
    height: Dp,
    contentWidth: Dp,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = boardColors()
    val phase = if (isRunning && !prefersReducedMotion()) rememberFlowPhase() else null
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawWithCache {
                val dots = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.14f to colors.gridDot,
                    0.88f to colors.gridDot,
                    1f to Color.Transparent,
                )
                val step = GridStep.toPx()
                onDrawBehind { drawDots(dots, step) }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(modifier = Modifier.widthIn(max = contentWidth).fillMaxWidth()) {
            val layout = remember(maxWidth, height) { BoardLayout(maxWidth, height) }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawWithCache {
                        val circuit = Circuit(layout, density)
                        val glow = glowBrush(layout, colors, density)
                        onDrawBehind {
                            drawCircuit(layout, circuit, colors, glow, phase?.value ?: 0)
                        }
                    },
            )
            BoardPart.entries.forEach { part ->
                val at = layout.center(part)
                val size = layout.radius * part.scale
                GameImage(
                    image = part.image,
                    size = size,
                    modifier = Modifier.offset(
                        x = at.x.dp - size / 2,
                        y = at.y.dp - size / 2 - part.raise,
                    ),
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        top = layout.center(BoardPart.SOLAR).y.dp - ChipHeight / 2,
                        end = spacing.medium,
                    ),
                horizontalArrangement = Arrangement.spacedBy(spacing.small),
            ) {
                BoardChip(text = "12:00", colors = colors, icon = Icons.Filled.WbSunny)
                BoardChip(text = "+20 / −13 rW", colors = colors)
            }
        }
    }
}

private val GridStep = 20.dp
private val ChipHeight = 32.dp

/** The parts of the plan. The splitter is a tall cabinet with sockets under it: smaller, higher. */
private enum class BoardPart(
    val image: ImageResource,
    val scale: Float = 1.45f,
    val raise: Dp = 0.dp,
) {
    SOLAR(SharedRes.images.onboarding_solar_panel),
    BATTERY(SharedRes.images.onboarding_battery),
    SPLITTER(SharedRes.images.onboarding_splitter, scale = 1.2f, raise = 3.dp),
    LIGHT(SharedRes.images.onboarding_ceiling_light),
    TURRET(SharedRes.images.onboarding_auto_turret),
    BOX(SharedRes.images.onboarding_wood_box),
    CONVEYOR(SharedRes.images.onboarding_conveyor),
    FURNACE(SharedRes.images.onboarding_furnace),
}

/** Where the parts stand, in dp: a column of power on the left, ore coming down on the right. */
@Immutable
private class BoardLayout(width: Dp, height: Dp) {
    private val gaps = when {
        height >= 290.dp -> Gaps(radius = 22f, feed = 19f, split = 19f, drop = 28f)
        height >= 268.dp -> Gaps(radius = 20f, feed = 16f, split = 15f, drop = 22f)
        else -> Gaps(radius = 18f, feed = 15f, split = 13f, drop = 20f)
    }
    private val r = gaps.radius
    val radius = r.dp

    private val left = width.value * 0.2f
    private val middle = width.value * 0.5f
    private val right = width.value * 0.8f

    private val bottomRow = height.value - r - 4f
    private val conveyorRow = bottomRow - 2 * r - gaps.feed
    private val splitterRow = conveyorRow - 2 * r - gaps.split
    private val solarRow = r + 2f

    fun center(part: BoardPart): Offset = when (part) {
        BoardPart.SOLAR -> Offset(left, solarRow)
        BoardPart.BATTERY -> Offset(left, (solarRow + splitterRow) / 2)
        BoardPart.SPLITTER -> Offset(left, splitterRow)
        BoardPart.LIGHT -> Offset(left, bottomRow)
        BoardPart.TURRET -> Offset(middle, bottomRow)
        BoardPart.BOX -> Offset(right, conveyorRow - 2 * r - gaps.drop)
        BoardPart.CONVEYOR -> Offset(right, conveyorRow)
        BoardPart.FURNACE -> Offset(right, bottomRow)
    }

    /** Where a line leaves [part], [shift] radii off its middle, on the part's own edge. */
    fun outlet(part: BoardPart, shift: Float = 0f): Offset = edge(part, shift, side = 1f)

    fun inlet(part: BoardPart, shift: Float = 0f): Offset = edge(part, shift, side = -1f)

    private fun edge(part: BoardPart, shift: Float, side: Float): Offset {
        val dx = shift * r
        return center(part) + Offset(dx, side * sqrt(r * r - dx * dx))
    }

    private class Gaps(val radius: Float, val feed: Float, val split: Float, val drop: Float)
}

/** The plan's wires and pipes in pixels, and the ends they plug into. */
private class Circuit(layout: BoardLayout, private val density: Float) {
    val wires = listOf(
        layout.outlet(BoardPart.SOLAR) to layout.inlet(BoardPart.BATTERY),
        layout.outlet(BoardPart.BATTERY) to layout.inlet(BoardPart.SPLITTER),
        layout.outlet(BoardPart.SPLITTER, -0.55f) to layout.inlet(BoardPart.LIGHT),
        layout.outlet(BoardPart.SPLITTER) to layout.inlet(BoardPart.TURRET),
        layout.outlet(BoardPart.SPLITTER, 0.55f) to layout.inlet(BoardPart.CONVEYOR, -0.74f),
    ).inPixels()
    val pipes = listOf(
        layout.outlet(BoardPart.BOX) to layout.inlet(BoardPart.CONVEYOR),
        layout.outlet(BoardPart.CONVEYOR) to layout.inlet(BoardPart.FURNACE),
    ).inPixels()
    val wirePath = wires.toPath()
    val pipePath = pipes.toPath()

    /** What runs through them, once per step of the flow, so a frame builds nothing. */
    val flows: List<PathEffect> = List(BoardPalette.FLOW_PHASES) { index ->
        val period = (BoardPalette.FLOW_DASH + BoardPalette.FLOW_GAP) * density
        PathEffect.dashPathEffect(
            intervals = floatArrayOf(
                BoardPalette.FLOW_DASH * density,
                BoardPalette.FLOW_GAP * density,
            ),
            phase = period * (BoardPalette.FLOW_PHASES - index) / BoardPalette.FLOW_PHASES,
        )
    }

    private fun List<Pair<Offset, Offset>>.inPixels() =
        map { (from, to) -> from * density to to * density }

    private fun List<Pair<Offset, Offset>>.toPath() = Path().also { path ->
        forEach { (from, to) ->
            val slack = max(20f * density, (to.y - from.y) * 0.8f)
            path.moveTo(from.x, from.y)
            path.cubicTo(from.x, from.y + slack, to.x, to.y - slack, to.x, to.y)
        }
    }
}

@Composable
private fun rememberFlowPhase(): State<Int> =
    rememberInfiniteTransition(label = "onboarding-flow").animateValue(
        initialValue = 0,
        targetValue = BoardPalette.FLOW_PHASES,
        typeConverter = Int.VectorConverter,
        animationSpec = infiniteRepeatable(
            tween(BoardPalette.FLOW_PERIOD_MS, easing = LinearEasing),
        ),
        label = "onboarding-flow-phase",
    )

private fun DrawScope.drawDots(brush: Brush, step: Float) {
    // From the middle out, so that the dots sit the same on both sides of the parts.
    val columns = (size.width / 2 / step).toInt()
    val rows = (size.height / step).toInt()
    for (column in -columns..columns) {
        for (row in 0..rows) {
            drawCircle(
                brush = brush,
                radius = 1.2f * density,
                center = Offset(size.width / 2 + column * step, step / 2 + row * step),
            )
        }
    }
}

private fun glowBrush(layout: BoardLayout, colors: BoardColors, density: Float): Brush {
    val color = colors.glow(GlowTint.WARM)
    return Brush.radialGradient(
        0.5f to color.copy(alpha = colors.glowCoreAlpha),
        1f to color.copy(alpha = 0f),
        center = layout.center(BoardPart.LIGHT) * density,
        radius = layout.radius.value * GLOW_RADII * density,
    )
}

private fun DrawScope.drawCircuit(
    layout: BoardLayout,
    circuit: Circuit,
    colors: BoardColors,
    glow: Brush,
    phase: Int,
) {
    val radius = layout.radius.toPx()
    drawCircle(glow, radius * GLOW_RADII, layout.center(BoardPart.LIGHT) * density)
    drawCharge(layout.center(BoardPart.BATTERY) * density, radius + 6 * density, colors)

    val flow = circuit.flows[phase % BoardPalette.FLOW_PHASES]
    fun line(path: Path, color: Color, width: Float, effect: PathEffect? = null) = drawPath(
        path = path,
        color = color,
        style = Stroke(width * density, cap = StrokeCap.Round, pathEffect = effect),
    )
    line(circuit.wirePath, colors.casing, BoardPalette.WIRE_OUTLINE)
    line(circuit.wirePath, BoardPalette.PowerPort, BoardPalette.WIRE_STROKE)
    line(circuit.wirePath, BoardPalette.PowerFlow, BoardPalette.FLOW_STROKE, flow)
    line(circuit.pipePath, colors.casing, BoardPalette.PIPE_OUTLINE)
    line(circuit.pipePath, BoardPalette.IndustrialPipe, BoardPalette.PIPE_STROKE)
    line(circuit.pipePath, BoardPalette.IndustrialFlow, BoardPalette.PIPE_FLOW_STROKE, flow)

    BoardPart.entries.forEach { part ->
        val center = layout.center(part) * density
        drawCircle(colors.nodeFill, radius, center)
        drawCircle(
            colors.nodeStroke, radius, center, style = Stroke(BoardPalette.NODE_STROKE * density),
        )
    }
    val rim = Stroke(BoardPalette.PORT_RIM * density)
    circuit.wires.forEach { (from, to) ->
        drawPowerPort(from, colors.portRim, rim)
        drawPowerPort(to, colors.portRim, rim)
    }
    circuit.pipes.forEach { (from, to) ->
        drawPipePort(from, colors.portRim, rim)
        drawPipePort(to, colors.portRim, rim)
    }
}

/** The battery's ring, which the sun has nearly filled. */
private fun DrawScope.drawCharge(center: Offset, radius: Float, colors: BoardColors) {
    val stroke = Stroke(BoardPalette.RING_WIDTH * density)
    drawCircle(colors.ringTrack, radius, center, style = stroke)
    drawArc(
        color = colors.charge,
        startAngle = -90f,
        sweepAngle = 360f * BATTERY_CHARGE,
        useCenter = false,
        topLeft = center - Offset(radius, radius),
        size = Size(radius * 2, radius * 2),
        style = stroke,
    )
}

private fun DrawScope.drawPowerPort(at: Offset, rimColor: Color, rim: Stroke) {
    val half = 4 * density
    val topLeft = at - Offset(half, half)
    val size = Size(half * 2, half * 2)
    drawRect(BoardPalette.PowerPort, topLeft, size)
    drawRect(rimColor, topLeft, size, style = rim)
}

private fun DrawScope.drawPipePort(at: Offset, rimColor: Color, rim: Stroke) {
    val radius = 4.8f * density
    drawCircle(BoardPalette.IndustrialPort, radius, at)
    drawCircle(rimColor, radius, at, style = rim)
}

private const val GLOW_RADII = 1.8f
private const val BATTERY_CHARGE = 0.87f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BoardChip(text: String, colors: BoardColors, icon: ImageVector? = null) {
    Surface(
        modifier = Modifier.height(ChipHeight),
        shape = MaterialTheme.shapes.small,
        color = colors.pillFill,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, colors.pillStroke),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(text = text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
