package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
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
private const val WIRE_SAG_SHARE = 0.25f
private const val WIRE_SAG_LIMIT = 80f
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

/** A wire's quadratic Bézier, in board units. */
data class WireCurve(val start: Offset, val control: Offset, val end: Offset) {
    fun point(t: Float): Offset {
        val u = 1f - t
        return start * (u * u) + control * (2f * u * t) + end * (t * t)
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

/** Sags below its chord by a quarter of its length, at most [WIRE_SAG_LIMIT]. */
fun wireCurve(from: Offset, to: Offset): WireCurve {
    val middle = (from + to) / 2f
    val sag = min(WIRE_SAG_SHARE * (to - from).getDistance(), WIRE_SAG_LIMIT)
    return WireCurve(start = from, control = middle + Offset(0f, sag), end = to)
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
    left = min(curve.start.x, min(curve.control.x, curve.end.x)) - WIRE_CULL_MARGIN,
    top = min(curve.start.y, min(curve.control.y, curve.end.y)) - WIRE_CULL_MARGIN,
    right = max(curve.start.x, max(curve.control.x, curve.end.x)) + WIRE_CULL_MARGIN,
    bottom = max(curve.start.y, max(curve.control.y, curve.end.y)) + WIRE_CULL_MARGIN,
).overlaps(rect)

/** Room kept between a revealed node and the edge of the view, in dp. */
private const val REVEAL_MARGIN = 16f

/**
 * The transform that brings the node at [node] (board units), with its ports above and its
 * label below, into the view's band from [viewTop] to [viewBottom] (dp, less a margin), moving
 * the board up or down as little as it can. A band too short for the node centres it. Null
 * when the node is in the band already.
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
        bottom - top > bandBottom - bandTop -> (bandTop + bandBottom) / 2f - centre
        bottom > bandBottom -> bandBottom - bottom
        top < bandTop -> bandTop - top
        else -> return null
    }
    return transform.panned(Offset(0f, shift))
}

/**
 * Shows every element, with its label room, inside [viewport] less [padding], centred and at
 * the largest scale allowed; the default transform for an empty plan or an empty viewport.
 */
fun fitTransform(plan: ElectricityPlan, viewport: Size, padding: Float = 48f): BoardTransform =
    fitTransform(plan.elements, viewport, padding)

/** As [fitTransform] for a plan, for just [elements]: a circuit inserted far off, say. */
fun fitTransform(
    elements: List<PlacedElement>,
    viewport: Size,
    padding: Float = 48f,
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
    val scale = fit.coerceIn(MIN_SCALE, MAX_SCALE)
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
