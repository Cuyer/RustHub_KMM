package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// The board's geometry, in board units (dp at scale 1); pure math, tested in commonTest.

const val NODE_RADIUS = 28f
const val PORT_SIZE = 10f
const val PORT_TOUCH_RADIUS_DP = 24f
const val MIN_SCALE = 0.3f
const val MAX_SCALE = 3f

/** Room under (and beside) a node for its label and value. */
const val LABEL_MARGIN = 40f

/** Room around a wire's curve for its stroke and its value pill. */
private const val WIRE_CULL_MARGIN = 16f
private const val WIRE_REACH_SHARE = 0.4f
private const val WIRE_REACH_MIN = 40f
private const val WIRE_REACH_MAX = 120f
private const val WIRE_HIT_STEPS = 24

/** Where the board sits on screen: `screen = board × scale + offset`. */
data class BoardTransform(val offset: Offset = Offset.Zero, val scale: Float = 1f) {

    fun toScreen(board: Offset): Offset = board * scale + offset

    fun toBoard(screen: Offset): Offset = (screen - offset) / scale

    fun panned(by: Offset): BoardTransform = copy(offset = offset + by)

    /** Scales by [factor] within [MIN_SCALE]..[MAX_SCALE], keeping [focus] over one point. */
    fun zoomed(factor: Float, focus: Offset): BoardTransform {
        if (!factor.isFinite() || factor <= 0f) return this
        val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val anchor = toBoard(focus)
        return BoardTransform(offset = focus - anchor * newScale, scale = newScale)
    }
}

/** A wire's cubic Bézier, in board units. */
data class WireCurve(
    val start: Offset,
    val control1: Offset,
    val control2: Offset,
    val end: Offset,
) {
    fun point(t: Float): Offset {
        val u = 1f - t
        return start * (u * u * u) + control1 * (3f * u * u * t) +
            control2 * (3f * u * t * t) + end * (t * t * t)
    }
}

/**
 * A port on its element's rim (y grows down): inputs across the top half and outputs across
 * the bottom half, each spread evenly from left to right.
 */
fun portPosition(element: PlacedElement, component: ElectricityComponent, port: IoPort): Offset {
    val ports = component.ports(port.direction)
    val index = ports.indexOfFirst { it === port }.takeIf { it >= 0 } ?: ports.indexOf(port)
    if (index < 0) return rimFallback(element, port.direction)
    return rimPoint(element, port.direction, index, ports.size)
}

/**
 * Leaves its output ([from], on a rim's bottom) straight down and enters its input ([to], on a
 * rim's top) from straight above, so it shows which port it meets even beside another. Each
 * end reaches out by [WIRE_REACH_SHARE] of its length, within [WIRE_REACH_MIN] and
 * [WIRE_REACH_MAX]. A wire up into an input above and within reach to either side loops out
 * to the side it heads to, right when straight up, rather than back through its parts.
 */
fun wireCurve(from: Offset, to: Offset): WireCurve {
    val reach = (WIRE_REACH_SHARE * (to - from).getDistance())
        .coerceIn(WIRE_REACH_MIN, WIRE_REACH_MAX)
    val side = when {
        to.y > from.y || abs(to.x - from.x) >= reach -> 0f
        to.x < from.x -> -reach
        else -> reach
    }
    return WireCurve(
        start = from,
        control1 = from + Offset(side, reach),
        control2 = to + Offset(side, -reach),
        end = to,
    )
}

/**
 * [wire]'s curve on [plan]'s board. An end whose element is not in the catalog, or whose port
 * the catalog no longer lists, sits at the rim's top (input) or bottom (output), so the wire
 * stays drawn; null only when an element is missing from the plan.
 */
fun wireCurve(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    wire: Wire,
): WireCurve? {
    val from = endPosition(plan, catalog, wire.fromElementId, wire.fromPort, PortDirection.OUTPUT)
    val to = endPosition(plan, catalog, wire.toElementId, wire.toPort, PortDirection.INPUT)
    return if (from == null || to == null) null else wireCurve(from, to)
}

/** The port within [PORT_TOUCH_RADIUS_DP] of screen distance from [board], the nearest first. */
fun hitPort(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    board: Offset,
    scale: Float,
): PortRef? {
    val tolerance = PORT_TOUCH_RADIUS_DP / scale
    var best: PortRef? = null
    var bestDistance = tolerance
    for (element in plan.elements) {
        val component = catalog[element.shortName] ?: continue
        for (direction in PortDirection.entries) {
            val ports = component.ports(direction)
            ports.forEachIndexed { index, port ->
                val position = rimPoint(element, direction, index, ports.size)
                val distance = (position - board).getDistance()
                if (distance <= bestDistance) {
                    bestDistance = distance
                    best = PortRef(element.id, port.name)
                }
            }
        }
    }
    return best
}

/** The element whose node holds [board], the one drawn last (on top) first. */
fun hitElement(plan: ElectricityPlan, board: Offset): String? = plan.elements
    .lastOrNull { (Offset(it.x, it.y) - board).getDistance() <= NODE_RADIUS }
    ?.id

/** The wire within [PORT_TOUCH_RADIUS_DP] of screen distance from [board], the nearest first. */
fun hitWire(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    board: Offset,
    scale: Float,
): String? {
    var best: String? = null
    var bestDistance = PORT_TOUCH_RADIUS_DP / scale
    for (wire in plan.wires) {
        val curve = wireCurve(plan, catalog, wire) ?: continue
        var previous = curve.start
        for (step in 1..WIRE_HIT_STEPS) {
            val next = curve.point(step.toFloat() / WIRE_HIT_STEPS)
            val distance = distanceToSegment(board, previous, next)
            if (distance <= bestDistance) {
                bestDistance = distance
                best = wire.id
            }
            previous = next
        }
    }
    return best
}

/** The part of the board the viewport shows. */
fun visibleRect(transform: BoardTransform, viewport: Size): Rect = Rect(
    topLeft = transform.toBoard(Offset.Zero),
    bottomRight = transform.toBoard(Offset(viewport.width, viewport.height)),
)

/** Whether the node, with its label below and beside it, meets [rect]. */
fun isVisible(element: PlacedElement, rect: Rect): Boolean = Rect(
    left = element.x - NODE_RADIUS - LABEL_MARGIN,
    top = element.y - NODE_RADIUS,
    right = element.x + NODE_RADIUS + LABEL_MARGIN,
    bottom = element.y + NODE_RADIUS + LABEL_MARGIN,
).overlaps(rect)

/** Whether the curve's hull (which holds the whole curve), with its stroke, meets [rect]. */
fun isVisible(curve: WireCurve, rect: Rect): Boolean = Rect(
    left = minOf(curve.start.x, curve.control1.x, curve.control2.x, curve.end.x) -
        WIRE_CULL_MARGIN,
    top = minOf(curve.start.y, curve.control1.y, curve.control2.y, curve.end.y) -
        WIRE_CULL_MARGIN,
    right = maxOf(curve.start.x, curve.control1.x, curve.control2.x, curve.end.x) +
        WIRE_CULL_MARGIN,
    bottom = maxOf(curve.start.y, curve.control1.y, curve.control2.y, curve.end.y) +
        WIRE_CULL_MARGIN,
).overlaps(rect)

/** Room kept between a revealed node and the edge of the view, in dp. */
private const val REVEAL_MARGIN = 16f

/**
 * The transform that brings the node at [node] (board units), with its ports above and its
 * label below, into the view's band from [viewTop] to [viewBottom] (dp, less a margin), moving
 * the board up or down as little as it can. Null when the node is in the band already, or the
 * band is too short to show it (a tall sheet over most of the board): moving would only take
 * the rest of the plan away.
 */
fun revealTransform(
    transform: BoardTransform,
    node: Offset,
    viewTop: Float,
    viewBottom: Float,
): BoardTransform? {
    val centre = transform.toScreen(node).y
    val top = centre - (NODE_RADIUS + PORT_SIZE) * transform.scale
    val bottom = centre + (NODE_RADIUS + LABEL_MARGIN) * transform.scale
    val bandTop = viewTop + REVEAL_MARGIN
    val bandBottom = viewBottom - REVEAL_MARGIN
    val shift = when {
        bottom - top > bandBottom - bandTop -> return null
        bottom > bandBottom -> bandBottom - bottom
        top < bandTop -> bandTop - top
        else -> return null
    }
    return transform.panned(Offset(0f, shift))
}

/**
 * Where the board was before a sheet moved it to show the tapped part, to go back there when
 * the sheet closes: a part at the end of a long plan would otherwise leave the view far down.
 */
class RevealMemory {
    private var before: BoardTransform? = null
    private var revealed: BoardTransform? = null

    /** The board moves [from] here [to] show a part; with a sheet up, the first place counts. */
    fun reveal(from: BoardTransform, to: BoardTransform) {
        if (before == null || from != revealed) before = from
        revealed = to
    }

    /** The sheet closed with the board at [current]: where to go back, null to stay. */
    fun close(current: BoardTransform): BoardTransform? {
        val back = before?.takeIf { current == revealed }
        before = null
        revealed = null
        return back
    }
}

/**
 * Shows every element, with its label room, inside [viewport] less [padding], centred and at
 * the largest scale allowed; the default transform for an empty plan or an empty viewport.
 */
fun fitTransform(
    plan: ElectricityPlan,
    viewport: Size,
    padding: Float = 48f,
    minScale: Float = MIN_SCALE,
): BoardTransform = fitTransform(plan.elements, viewport, padding, minScale)

/** As [fitTransform] for a plan, for just [elements]: a circuit inserted far off, say. */
fun fitTransform(
    elements: List<PlacedElement>,
    viewport: Size,
    padding: Float = 48f,
    /** The board's own zoom floor by default; a read-only preview may go below it. */
    minScale: Float = MIN_SCALE,
): BoardTransform {
    if (elements.isEmpty() || !(viewport.width > 0f && viewport.height > 0f)) {
        return BoardTransform()
    }
    val margin = NODE_RADIUS + LABEL_MARGIN
    val left = elements.minOf { it.x } - margin
    val top = elements.minOf { it.y } - margin
    val right = elements.maxOf { it.x } + margin
    val bottom = elements.maxOf { it.y } + margin
    val fit = min(
        (viewport.width - 2 * padding) / (right - left),
        (viewport.height - 2 * padding) / (bottom - top),
    )
    val scale = fit.coerceIn(minScale, MAX_SCALE)
    val centre = Offset((left + right) / 2f, (top + bottom) / 2f)
    return BoardTransform(
        offset = Offset(viewport.width / 2f, viewport.height / 2f) - centre * scale,
        scale = scale,
    )
}

private fun rimPoint(
    element: PlacedElement,
    direction: PortDirection,
    index: Int,
    count: Int,
): Offset {
    val step = (index + 1) * PI / (count + 1)
    val angle = if (direction == PortDirection.INPUT) PI + step else PI - step
    return Offset(
        element.x + NODE_RADIUS * cos(angle).toFloat(),
        element.y + NODE_RADIUS * sin(angle).toFloat(),
    )
}

/** The top (input) or bottom (output) of the rim, for a port the catalog does not list. */
private fun rimFallback(element: PlacedElement, direction: PortDirection): Offset {
    val dy = if (direction == PortDirection.INPUT) -NODE_RADIUS else NODE_RADIUS
    return Offset(element.x, element.y + dy)
}

private fun endPosition(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    elementId: String,
    portName: String,
    direction: PortDirection,
): Offset? {
    val element = plan.elements.firstOrNull { it.id == elementId } ?: return null
    val component = catalog[element.shortName] ?: return rimFallback(element, direction)
    val ports = component.ports(direction)
    val index = ports.indexOfFirst { it.name == portName }
    if (index < 0) return rimFallback(element, direction)
    return rimPoint(element, direction, index, ports.size)
}

private fun ElectricityComponent.ports(direction: PortDirection): List<IoPort> =
    if (direction == PortDirection.INPUT) inputs else outputs

private fun distanceToSegment(point: Offset, a: Offset, b: Offset): Float {
    val ab = b - a
    val lengthSquared = ab.x * ab.x + ab.y * ab.y
    if (lengthSquared == 0f) return (point - a).getDistance()
    val ap = point - a
    val t = ((ap.x * ab.x + ap.y * ab.y) / lengthSquared).coerceIn(0f, 1f)
    return (point - (a + ab * t)).getDistance()
}

/**
 * The rect behind a node's [label] and [value], which start at [top] under [center]. It is
 * drawn over the wires, so a wire that leaves the node's bottom port does not run through the
 * text.
 */
fun labelBackdrop(center: Offset, top: Float, label: IntSize, value: IntSize?): Rect {
    val width = maxOf(label.width, value?.width ?: 0)
    val height = label.height + (value?.height ?: 0)
    val pad = BoardPalette.LABEL_BACKDROP_PAD
    return Rect(
        left = center.x - width / 2f - pad,
        top = top - pad,
        right = center.x + width / 2f + pad,
        bottom = top + height + pad,
    )
}
