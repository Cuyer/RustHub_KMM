package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValue
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.electricity_board_empty
import pl.cuyer.rusthub.electricity_charging
import pl.cuyer.rusthub.electricity_draining
import pl.cuyer.rusthub.electricity_unknown_element
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import pl.cuyer.rusthub.ui.theme.spacing
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import pl.cuyer.rusthub.domain.model.electricity.ConveyorIdle
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.ItemToken
import pl.cuyer.rusthub.presentation.features.electricity.editor.simulation.TOKEN_FLIGHT_MS
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import androidx.compose.runtime.withFrameMillis
import kotlinx.collections.immutable.persistentListOf

/** Live gesture state (plan Task 10), drawn over the plan; positions in board units. */
@Immutable
data class BoardOverlay(
    /** An element being dragged, and its live centre. */
    val moving: Pair<String, Offset>? = null,
    /** A connection being dragged, from its port to the finger. */
    val connectFrom: Offset? = null,
    val connectTo: Offset? = null,
    /** Whether that port is an input, which the curve then enters from above. */
    val connectFromInput: Boolean = false,
    /** The ports a connection in progress may end on. */
    val lit: ImmutableSet<PortRef> = persistentSetOf(),
    val hover: PortRef? = null,
    /** The port whose name the bubble shows: one held, or the lit one under a wire's end. */
    val named: PortRef? = null,
) {
    companion object {
        val None = BoardOverlay()
    }
}

/**
 * The board: one [Spacer] drawn from a cache rebuilt only when the plan, its readings or the
 * selection change. [transform] and [overlay] are read while drawing, so panning, zooming and
 * dragging redraw without recomposing, and the flow dashes step through precomputed strokes.
 */
@Composable
fun BoardCanvas(
    state: ElectricityEditorState,
    transform: () -> BoardTransform,
    overlay: () -> BoardOverlay,
    modifier: Modifier = Modifier,
) {
    val plan = state.plan
    val catalog = state.catalog
    val readings = state.readings
    val selection = state.selection
    val pendingPort = state.pendingPort
    val fontScale = LocalDensity.current.fontScale
    val textMeasurer = rememberTextMeasurer()
    val texts = remember(textMeasurer, fontScale) { BoardTexts(textMeasurer, fontScale) }
    val baseStyle = MaterialTheme.typography.labelSmall
    val words = BoardWords(
        charging = stringResource(SharedRes.strings.electricity_charging),
        draining = stringResource(SharedRes.strings.electricity_draining),
        unknown = stringResource(SharedRes.strings.electricity_unknown_element),
        idle = conveyorIdleWords(),
    )
    val storage = state.storage
    val activePipes = state.simulation?.activePipes ?: persistentSetOf()
    // Item tokens fly in real time, read while drawing; none with reduced motion (spec B5).
    val reduceMotion = prefersReducedMotion()
    val tokens = if (reduceMotion) persistentListOf() else state.simulation?.tokens.orEmpty()
    val itemPainters = rememberItemPainters(tokens, storage)
    val tokenClock = remember { mutableLongStateOf(0L) }
    val tokenStarts = remember { HashMap<Long, Long>() }
    val flying = tokens.isNotEmpty()
    LaunchedEffect(flying) {
        while (flying) withFrameMillis { tokenClock.longValue = it }
    }
    val painters = rememberIconPainters(plan, catalog)
    val flowing = readings?.snapshot?.wires?.values?.any { it.amount > 0 } == true ||
        activePipes.isNotEmpty()
    val spraying = remember(plan, readings) {
        val elements = readings?.snapshot?.elements
        plan?.elements.orEmpty().any { isSpraying(it.shortName, elements?.get(it.id)) }
    }
    // Each store's ring eases to a new level rather than jumping; the clock is read while
    // drawing, so the animation redraws the board without recomposing it.
    val levels = remember(plan, catalog, readings, storage) {
        storeLevels(plan, catalog, readings, storage)
    }
    val levelAnimator = remember { LevelAnimator() }
    val levelClock = remember { mutableLongStateOf(0L) }
    LaunchedEffect(levelAnimator, levels) { animateLevels(levelAnimator, levels, levelClock) }
    // Nothing animates while nothing flows or sprays.
    val flowPhase = if (flowing || spraying) rememberFlowPhase() else null

    Box(modifier = modifier) {
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val scene = if (plan == null) {
                        null
                    } else {
                        texts.style(baseStyle)
                        buildScene(
                            plan, catalog, readings, painters, texts, words, storage, activePipes,
                        )
                    }
                    val strokes = BoardStrokes()
                    val gridPaint = Paint().apply {
                        color = BoardPalette.GridDot
                        strokeWidth = BoardPalette.GRID_DOT_DP * density
                        strokeCap = StrokeCap.Round
                    }
                    val grid = GridPoints()
                    val scratch = Path()
                    onDrawBehind {
                        drawRect(BoardPalette.Background)
                        val current = transform()
                        drawGrid(current, gridPaint, grid)
                        if (scene != null) {
                            drawScene(
                                scene = scene,
                                transform = current,
                                overlay = overlay(),
                                phase = (flowPhase?.value ?: 0) % BoardPalette.FLOW_PHASES,
                                strokes = strokes,
                                selection = selection,
                                pendingPort = pendingPort,
                                scratch = scratch,
                                levels = levelAnimator,
                                levelNanos = levelClock.longValue,
                                tokens = tokenDraws(
                                    tokens, tokenClock.longValue, tokenStarts, itemPainters,
                                ),
                            )
                        }
                    }
                },
        )
        // Simulation mode has no + to tap, so the hint stays in edit mode.
        if (plan != null && plan.elements.isEmpty() && state.simulation == null) {
            Text(
                text = stringResource(SharedRes.strings.electricity_board_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = BoardPalette.Label,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = spacing.large),
            )
        }
    }
}

@Immutable
private data class BoardWords(
    val charging: String,
    val draining: String,
    val unknown: String,
    val idle: Map<ConveyorIdle, String>,
)

/** One Coil painter per distinct icon, kept while the plan uses that icon. */
@Composable
private fun rememberIconPainters(
    plan: ElectricityPlan?,
    catalog: ImmutableMap<String, ElectricityComponent>,
): Map<String, Painter> {
    val urls = remember(plan?.elements, catalog) {
        plan?.elements.orEmpty().mapNotNull { catalog[it.shortName]?.iconUrl }.distinct()
    }
    val context = LocalPlatformContext.current
    val painters = HashMap<String, Painter>(urls.size)
    for (url in urls) {
        key(url) {
            val request = remember(url, context) {
                ImageRequest.Builder(context).data(url).size(ICON_REQUEST_PX).build()
            }
            painters[url] = rememberAsyncImagePainter(model = request)
        }
    }
    // The same painters for the same icons: the draw cache is not rebuilt on recomposition.
    return remember(urls) { painters }
}

@Composable
private fun rememberFlowPhase(): State<Int> = rememberInfiniteTransition(label = "flow")
    .animateValue(
        initialValue = 0,
        targetValue = BoardPalette.FLOW_PHASES,
        typeConverter = Int.VectorConverter,
        animationSpec = infiniteRepeatable(
            tween(BoardPalette.FLOW_PERIOD_MS, easing = LinearEasing),
        ),
        label = "flowPhase",
    )

/**
 * Moves [animator] to [levels] and advances [clock] until every ring has arrived, about 30
 * times a second: a ring needs no more, and the board redraws whole on each change.
 */
private suspend fun animateLevels(
    animator: LevelAnimator,
    levels: Map<String, Int>,
    clock: MutableLongState,
) {
    var written = 0L
    withFrameNanos { now ->
        animator.retarget(levels, now)
        clock.longValue = now
        written = now
    }
    while (animator.isAnimating(clock.longValue)) {
        withFrameNanos { now ->
            if (now - written >= LEVEL_FRAME_NANOS || !animator.isAnimating(now)) {
                clock.longValue = now
                written = now
            }
        }
    }
}

/** Each store's level by element id, as its node shows it. */
private fun storeLevels(
    plan: ElectricityPlan?,
    catalog: Map<String, ElectricityComponent>,
    readings: PlanReadings?,
    storage: StorageCatalog,
): Map<String, Int> {
    val elements = readings?.snapshot?.elements ?: return emptyMap()
    return plan?.elements.orEmpty().mapNotNull { element ->
        nodeValue(catalog[element.shortName], elements[element.id], storage)
            .ringPercent()?.let { element.id to it }
    }.toMap()
}

private const val LEVEL_FRAME_NANOS = 33_000_000L

/** An item token's size on the board, in board units. */
private const val TOKEN_RADIUS = 7f
private const val TOKEN_RIM = 1.5f
private const val TOKEN_ICON = 12f

/** A hexagon's corners reach a little past a square port's sides, so both read the same size. */
private const val HEXAGON_SHARE = 1.15f

private const val ICON_REQUEST_PX = 96

/** Measured texts by kind and string, kept across rebuilds: an edit re-measures nothing. */
private class BoardTexts(private val measurer: TextMeasurer, fontScale: Float) {
    // Board text is drawn inside the board transform, so it is measured at 1 px per sp.
    private val density = Density(1f, fontScale)
    private val cache = HashMap<String, TextLayoutResult>()
    private var base: TextStyle? = null
    private var label = TextStyle.Default
    private var pill = TextStyle.Default
    private var mark = TextStyle.Default

    fun style(base: TextStyle) {
        if (base == this.base) return
        this.base = base
        cache.clear()
        label = base.copy(
            fontSize = BoardPalette.LABEL_SP.sp,
            lineHeight = (BoardPalette.LABEL_SP + 2).sp,
            color = BoardPalette.Label,
        )
        pill = base.copy(fontSize = BoardPalette.PILL_SP.sp, lineHeight = BoardPalette.PILL_SP.sp)
        mark = base.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }

    fun label(text: String): TextLayoutResult = measure("L", text, label)

    fun pill(text: String): TextLayoutResult = measure("P", text, pill)

    fun mark(text: String): TextLayoutResult = measure("M", text, mark)

    private fun measure(kind: String, text: String, style: TextStyle): TextLayoutResult {
        if (cache.size > MAX_CACHED_TEXTS) cache.clear()
        return cache.getOrPut("$kind|$text") {
            measurer.measure(
                text = text,
                style = style,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                constraints = Constraints(maxWidth = BoardPalette.LABEL_MAX_WIDTH),
                density = density,
            )
        }
    }

    private companion object {
        const val MAX_CACHED_TEXTS = 1024
    }
}

private class PortDraw(val ref: PortRef, val offset: Offset, val role: PortRole)

private class NodeDraw(
    val element: PlacedElement,
    val known: Boolean,
    val painter: Painter?,
    val label: TextLayoutResult,
    val value: TextLayoutResult?,
    /** The store's level for its ring, null for no ring. */
    val levelPercent: Int?,
    val water: Boolean,
    val problem: Boolean,
    val dimmed: Boolean,
    /** Port positions relative to the centre, so a dragged node carries them along. */
    val ports: List<PortDraw>,
    /** Whether a part with its own switch is on; null without one. */
    val switchLight: Boolean?,
    /** A lit lamp's glow, else null. */
    val glow: LampGlow?,
    /** A sprinkler that is spraying now. */
    val spraying: Boolean,
)

private class WireDraw(
    val id: String,
    val fromElementId: String,
    val toElementId: String,
    /** Each end relative to its element's centre, for a wire whose element is dragged. */
    val fromOffset: Offset,
    val toOffset: Offset,
    val curve: WireCurve,
    val path: Path,
    val water: Boolean,
    val industrial: Boolean,
    val color: Color,
    /** The dashed colour while it carries nothing. */
    val offColor: Color,
    val flowing: Boolean,
    /** Null until the plan has readings. */
    val pill: TextLayoutResult?,
    val pillState: PillState,
)

private class BoardScene(
    val nodes: List<NodeDraw>,
    val wires: List<WireDraw>,
    val unknownMark: TextLayoutResult,
    val problemMark: TextLayoutResult,
) {
    /** Each wire's curve by id, for the item tokens that follow them. */
    val curves: Map<String, WireCurve> = wires.associate { it.id to it.curve }
}

/** One item token this frame: its route, how far along it is, and its icon. */
private class TokenDraw(val route: List<String>, val progress: Float, val painter: Painter?)

/**
 * The tokens to draw at [nowMs]: each counts its flight from the first frame that saw it, and
 * one that has arrived is not drawn. [starts] keeps those first frames across draws.
 */
private fun tokenDraws(
    tokens: List<ItemToken>,
    nowMs: Long,
    starts: HashMap<Long, Long>,
    painters: Map<String, Painter>,
): List<TokenDraw> {
    if (tokens.isEmpty()) {
        starts.clear()
        return emptyList()
    }
    val live = tokens.mapTo(HashSet()) { it.id }
    starts.keys.retainAll(live)
    return tokens.mapNotNull { token ->
        val start = starts.getOrPut(token.id) { nowMs }
        val progress = (nowMs - start).toFloat() / TOKEN_FLIGHT_MS
        if (progress >= 1f) null else TokenDraw(token.route, progress, painters[token.item])
    }
}

/** Each token along its pipes, over the wires and under the nodes it passes. */
private fun DrawScope.drawTokens(scene: BoardScene, tokens: List<TokenDraw>) {
    for (token in tokens) {
        val curves = token.route.mapNotNull(scene.curves::get)
        if (curves.isEmpty() || curves.size != token.route.size) continue
        val along = token.progress * curves.size
        val index = along.toInt().coerceAtMost(curves.size - 1)
        val at = curves[index].point(along - index)
        drawCircle(BoardPalette.Background, TOKEN_RADIUS + TOKEN_RIM, at)
        drawCircle(BoardPalette.IndustrialFlow, TOKEN_RADIUS, at)
        val painter = token.painter ?: continue
        translate(at.x - TOKEN_ICON / 2f, at.y - TOKEN_ICON / 2f) {
            with(painter) { draw(Size(TOKEN_ICON, TOKEN_ICON)) }
        }
    }
}

/** One painter per item a token carries, kept while tokens carry it. */
@Composable
private fun rememberItemPainters(
    tokens: List<ItemToken>,
    storage: StorageCatalog,
): Map<String, Painter> {
    val items = remember(tokens) { tokens.mapTo(LinkedHashSet()) { it.item } }
    val context = LocalPlatformContext.current
    val painters = HashMap<String, Painter>(items.size)
    for (item in items) {
        val url = storage.items[item]?.iconUrl ?: continue
        key(item) {
            val request = remember(url, context) {
                ImageRequest.Builder(context).data(url).size(ICON_REQUEST_PX).build()
            }
            painters[item] = rememberAsyncImagePainter(model = request)
        }
    }
    return remember(items) { painters }
}

private fun buildScene(
    plan: ElectricityPlan,
    catalog: Map<String, ElectricityComponent>,
    readings: PlanReadings?,
    painters: Map<String, Painter>,
    texts: BoardTexts,
    words: BoardWords,
    storage: StorageCatalog,
    activePipes: Set<String>,
): BoardScene {
    val problems = readings?.problems.orEmpty()
    val problemElements = problems
        .filter { it.type != PlanProblemType.UNKNOWN_ELEMENT }
        .mapNotNullTo(HashSet()) { it.elementId }
    val nodes = plan.elements.map { element ->
        val component = catalog[element.shortName]
        val reading = readings?.snapshot?.elements?.get(element.id)
        val value = nodeValue(component, reading, storage)
        val valueText = value.text(
            charging = words.charging,
            draining = words.draining,
            itemName = { storage.items[it]?.name ?: it },
            idle = { words.idle[it].orEmpty() },
        )
        val center = Offset(element.x, element.y)
        NodeDraw(
            element = element,
            known = component != null,
            painter = component?.iconUrl?.let(painters::get),
            label = texts.label(element.settings.label ?: component?.name ?: words.unknown),
            value = valueText.takeIf { it.isNotEmpty() }?.let(texts::label),
            levelPercent = value.ringPercent(),
            water = component != null && IoKind.FLUID in component.kinds,
            problem = element.id in problemElements,
            dimmed = value is NodeValue.Demand && value.got == 0,
            ports = component?.let { known ->
                known.ports.map { port ->
                    PortDraw(
                        ref = PortRef(element.id, port.name),
                        offset = portPosition(element, known, port) - center,
                        role = portRole(port),
                    )
                }
            }.orEmpty(),
            switchLight = component?.let { switchLight(element, reading) },
            glow = component?.let { lampGlow(element.shortName, reading) },
            spraying = isSpraying(element.shortName, reading),
        )
    }
    val centres = plan.elements.associate { it.id to Offset(it.x, it.y) }
    val wires = plan.wires.mapNotNull { wire ->
        val curve = wireCurve(plan, catalog, wire) ?: return@mapNotNull null
        val reading = readings?.snapshot?.wires?.get(wire.id)
        val pill = wirePill(wire, reading, problems)
        val industrial = wire.kind == IoKind.INDUSTRIAL
        WireDraw(
            id = wire.id,
            fromElementId = wire.fromElementId,
            toElementId = wire.toElementId,
            fromOffset = curve.start - centres.getValue(wire.fromElementId),
            toOffset = curve.end - centres.getValue(wire.toElementId),
            curve = curve,
            path = Path().apply { trace(curve) },
            water = wire.kind == IoKind.FLUID,
            industrial = industrial,
            color = BoardPalette.wire(wire.color),
            offColor = BoardPalette.offWire(wire.color),
            flowing = if (industrial) wire.id in activePipes else (reading?.amount ?: 0) > 0,
            // A pipe carries items, not an amount a pill could show.
            pill = if (readings == null || industrial) null else texts.pill(pill.text),
            pillState = pill.state,
        )
    }
    return BoardScene(
        nodes = nodes,
        wires = wires,
        unknownMark = texts.mark("?"),
        problemMark = texts.mark("!"),
    )
}

private fun Path.trace(curve: WireCurve) {
    reset()
    moveTo(curve.start.x, curve.start.y)
    cubicTo(
        curve.control1.x,
        curve.control1.y,
        curve.control2.x,
        curve.control2.y,
        curve.end.x,
        curve.end.y,
    )
}

/** Every stroke the board uses, flow phases included, made once per cache. */
private class BoardStrokes {
    val wireOutline = Stroke(width = BoardPalette.WIRE_OUTLINE, cap = StrokeCap.Round)
    val wire = Stroke(width = BoardPalette.WIRE_STROKE, cap = StrokeCap.Round)
    val pipeOutline = Stroke(width = BoardPalette.PIPE_OUTLINE, cap = StrokeCap.Round)
    val pipe = Stroke(width = BoardPalette.PIPE_STROKE, cap = StrokeCap.Round)
    val selectedWire = Stroke(width = BoardPalette.SELECTED_WIRE_STROKE, cap = StrokeCap.Round)
    val off = Stroke(
        width = BoardPalette.WIRE_OFF_STROKE,
        pathEffect = PathEffect.dashPathEffect(
            floatArrayOf(BoardPalette.OFF_DASH, BoardPalette.OFF_DASH),
        ),
    )
    val nodeOutline = Stroke(width = BoardPalette.NODE_STROKE)
    val unknownOutline = Stroke(
        width = BoardPalette.NODE_STROKE,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)),
    )
    val ring = Stroke(width = BoardPalette.RING_WIDTH, cap = StrokeCap.Round)
    val problemRing = Stroke(width = BoardPalette.PROBLEM_RING_WIDTH)
    val selection = Stroke(width = BoardPalette.SELECTION_WIDTH)
    val portRim = Stroke(width = BoardPalette.PORT_RIM)

    /** An industrial port's hexagon around the origin, as wide as a power port. */
    val hexagon = Path().apply {
        val radius = PORT_SIZE / 2f * HEXAGON_SHARE
        for (corner in 0 until 6) {
            val angle = PI / 3.0 * corner + PI / 6.0
            val x = (radius * cos(angle)).toFloat()
            val y = (radius * sin(angle)).toFloat()
            if (corner == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    /** One soft glow per tint, centred on the origin: a lamp's is drawn translated. */
    private val glows: Array<Brush> = Array(GlowTint.entries.size) { index ->
        val color = BoardPalette.glow(GlowTint.entries[index])
        Brush.radialGradient(
            0f to color.copy(alpha = GLOW_CORE_ALPHA),
            0.5f to color.copy(alpha = GLOW_EDGE_ALPHA),
            1f to color.copy(alpha = 0f),
            center = Offset.Zero,
            radius = BoardPalette.GLOW_RADIUS,
        )
    }

    fun glow(tint: GlowTint): Brush = glows[tint.ordinal]
    val pill = Stroke(width = BoardPalette.PILL_STROKE)
    val connect = Stroke(
        width = BoardPalette.WIRE_STROKE,
        cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
    )

    /** Dashes that step forward, from output to input, as the phase grows. */
    val flow: Array<Stroke> = flowStrokes(BoardPalette.FLOW_STROKE)
    val pipeFlow: Array<Stroke> = flowStrokes(BoardPalette.PIPE_FLOW_STROKE)

    private fun flowStrokes(width: Float): Array<Stroke> {
        val period = BoardPalette.FLOW_DASH + BoardPalette.FLOW_GAP
        val phases = BoardPalette.FLOW_PHASES
        return Array(phases) { index ->
            Stroke(
                width = width,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(BoardPalette.FLOW_DASH, BoardPalette.FLOW_GAP),
                    phase = period * (phases - index) / phases,
                ),
            )
        }
    }
}

/** The grid's points, reused while the dot count stays the same (any pan). */
private class GridPoints {
    var points = FloatArray(0)
}

/** Dots every [BoardPalette.GRID_STEP] board units, in screen space so they stay crisp. */
private fun DrawScope.drawGrid(transform: BoardTransform, paint: Paint, grid: GridPoints) {
    if (transform.scale < BoardPalette.GRID_MIN_SCALE) return
    val step = BoardPalette.GRID_STEP * transform.scale * density
    val originX = transform.offset.x * density
    val originY = transform.offset.y * density
    val startX = originX + ceil(-originX / step) * step
    val startY = originY + ceil(-originY / step) * step
    val columns = floor((size.width - startX) / step).toInt() + 1
    val rows = floor((size.height - startY) / step).toInt() + 1
    if (columns <= 0 || rows <= 0) return
    if (grid.points.size != columns * rows * 2) grid.points = FloatArray(columns * rows * 2)
    val points = grid.points
    var index = 0
    for (row in 0 until rows) {
        val y = startY + row * step
        for (column in 0 until columns) {
            points[index++] = startX + column * step
            points[index++] = y
        }
    }
    drawIntoCanvas { it.drawRawPoints(PointMode.Points, points, paint) }
}

private fun DrawScope.drawScene(
    scene: BoardScene,
    transform: BoardTransform,
    overlay: BoardOverlay,
    phase: Int,
    strokes: BoardStrokes,
    selection: EditorSelection,
    pendingPort: PortRef?,
    scratch: Path,
    levels: LevelAnimator,
    levelNanos: Long,
    tokens: List<TokenDraw>,
) {
    val visible = visibleRect(transform, Size(size.width / density, size.height / density))
    val moving = overlay.moving
    val showPills = transform.scale >= BoardPalette.PILL_MIN_SCALE
    val showLabels = transform.scale >= BoardPalette.LABEL_MIN_SCALE
    // Board units are dp at scale 1 (BoardGeometry), so the transform adds the density.
    val px = density
    withTransform({
        translate(transform.offset.x * px, transform.offset.y * px)
        scale(transform.scale * px, transform.scale * px, pivot = Offset.Zero)
    }) {
        drawGlows(scene, moving, visible, phase, strokes)
        val wires = scene.wires
        for (i in wires.indices) {
            val wire = wires[i]
            val curve = liveCurve(wire, moving, scratch)
            if (curve == null && !isVisible(wire.curve, visible)) continue
            val path = if (curve == null) wire.path else scratch
            drawWire(wire, path, phase, strokes, selected = selection.isWire(wire.id))
        }
        drawSprays(scene, moving, visible, phase)
        drawTokens(scene, tokens)
        if (showPills) {
            for (i in wires.indices) {
                val wire = wires[i]
                val pill = wire.pill ?: continue
                val curve = liveCurve(wire, moving, scratch) ?: wire.curve
                if (!isVisible(curve, visible)) continue
                drawPill(curve.point(0.5f), pill, wire.pillState, wire.water, strokes)
            }
        }
        val nodes = scene.nodes
        for (i in nodes.indices) {
            val node = nodes[i]
            val center = node.center(moving)
            if (center == null && !isVisible(node.element, visible)) continue
            drawNode(
                node = node,
                level = node.levelPercent?.let { percent ->
                    levels.level(node.element.id, levelNanos) ?: percent.toFloat()
                },
                center = center ?: Offset(node.element.x, node.element.y),
                scene = scene,
                strokes = strokes,
                selected = selection.isElement(node.element.id),
                overlay = overlay,
                pendingPort = pendingPort,
                showLabels = showLabels,
            )
        }
        drawConnectLine(overlay, strokes, scratch)
    }
}

/**
 * Every lamp's glow, under the wires, pills and nodes, so it tints none of them. A warning
 * lamp shows its glow for half of each flow period.
 */
private fun DrawScope.drawGlows(
    scene: BoardScene,
    moving: Pair<String, Offset>?,
    visible: Rect,
    phase: Int,
    strokes: BoardStrokes,
) {
    val nodes = scene.nodes
    for (i in nodes.indices) {
        val node = nodes[i]
        val glow = node.glow ?: continue
        if (glow.blinks && phase >= BoardPalette.FLOW_PHASES / 2) continue
        val center = node.center(moving) ?: Offset(node.element.x, node.element.y)
        if (!isGlowVisible(center, visible)) continue
        translate(center.x, center.y) {
            drawCircle(strokes.glow(glow.tint), BoardPalette.GLOW_RADIUS, Offset.Zero)
        }
    }
}

/** Each spraying sprinkler's drops, over the wires and under the pills and nodes. */
private fun DrawScope.drawSprays(
    scene: BoardScene,
    moving: Pair<String, Offset>?,
    visible: Rect,
    phase: Int,
) {
    val drops = sprayFrames[phase]
    val nodes = scene.nodes
    for (i in nodes.indices) {
        val node = nodes[i]
        if (!node.spraying) continue
        val center = node.center(moving) ?: Offset(node.element.x, node.element.y)
        if (!Rect(center, SPRAY_EXTENT).overlaps(visible)) continue
        for (j in drops.indices) {
            val drop = drops[j]
            drawCircle(
                color = BoardPalette.Spray,
                radius = BoardPalette.SPRAY_DROP_RADIUS,
                center = center + drop.offset,
                alpha = drop.alpha,
            )
        }
    }
}

private const val SPRAY_EXTENT = NODE_RADIUS + BoardPalette.SPRAY_GAP +
    BoardPalette.SPRAY_REACH + BoardPalette.SPRAY_DROP_RADIUS

private fun EditorSelection.isWire(id: String) = this is EditorSelection.Wire && this.id == id

private fun EditorSelection.isElement(id: String) =
    this is EditorSelection.Element && this.id == id

/** The dragged node's live centre, or null when this node is not being dragged. */
private fun NodeDraw.center(moving: Pair<String, Offset>?): Offset? =
    moving?.takeIf { it.first == element.id }?.second

/** A wire with a dragged end follows it: traced into [scratch], else null. */
private fun liveCurve(wire: WireDraw, moving: Pair<String, Offset>?, scratch: Path): WireCurve? {
    if (moving == null) return null
    val (id, at) = moving
    if (wire.fromElementId != id && wire.toElementId != id) return null
    val start = if (wire.fromElementId == id) at + wire.fromOffset else wire.curve.start
    val end = if (wire.toElementId == id) at + wire.toOffset else wire.curve.end
    return wireCurve(start, end).also { scratch.trace(it) }
}

private fun DrawScope.drawWire(
    wire: WireDraw,
    path: Path,
    phase: Int,
    strokes: BoardStrokes,
    selected: Boolean,
) {
    if (selected) drawPath(path, BoardPalette.Accent, alpha = 0.35f, style = strokes.selectedWire)
    when {
        wire.industrial -> {
            drawPath(path, BoardPalette.WireOutline, style = strokes.pipeOutline)
            drawPath(path, BoardPalette.IndustrialPipe, style = strokes.pipe)
            if (wire.flowing) {
                drawPath(path, BoardPalette.IndustrialFlow, style = strokes.pipeFlow[phase])
            }
        }
        wire.water -> {
            drawPath(path, BoardPalette.WireOutline, style = strokes.pipeOutline)
            drawPath(path, BoardPalette.Pipe, style = strokes.pipe)
            if (wire.flowing) drawPath(path, BoardPalette.PipeFlow, style = strokes.pipeFlow[phase])
        }
        wire.flowing -> {
            drawPath(path, BoardPalette.WireOutline, style = strokes.wireOutline)
            drawPath(path, wire.color, style = strokes.wire)
            drawPath(path, BoardPalette.PowerFlow, style = strokes.flow[phase])
        }
        // Before the first readings a power wire is drawn solid in its colour.
        wire.pill == null -> {
            drawPath(path, BoardPalette.WireOutline, style = strokes.wireOutline)
            drawPath(path, wire.color, style = strokes.wire)
        }
        // A power wire carrying nothing is dashed, as when a switch is off.
        else -> drawPath(path, wire.offColor, style = strokes.off)
    }
}

private fun DrawScope.drawPill(
    at: Offset,
    text: TextLayoutResult,
    state: PillState,
    water: Boolean,
    strokes: BoardStrokes,
) {
    val width = max(BoardPalette.PILL_MIN_WIDTH, text.size.width + 2 * BoardPalette.PILL_PADDING)
    val height = BoardPalette.PILL_HEIGHT
    val topLeft = Offset(at.x - width / 2f, at.y - height / 2f)
    val pillSize = Size(width, height)
    val corner = CornerRadius(BoardPalette.PILL_CORNER)
    val normalWater = water && state == PillState.NORMAL
    val fill = if (normalWater) BoardPalette.WaterPillFill else BoardPalette.PillFill
    val outline = when {
        state == PillState.ERROR -> BoardPalette.ErrorStroke
        normalWater -> BoardPalette.WaterPillStroke
        else -> BoardPalette.PillStroke
    }
    val color = when {
        state == PillState.ERROR -> BoardPalette.Error
        state == PillState.OFF -> BoardPalette.Muted
        water -> BoardPalette.WaterPillText
        else -> BoardPalette.PillText
    }
    drawRoundRect(fill, topLeft, pillSize, corner)
    drawRoundRect(outline, topLeft, pillSize, corner, style = strokes.pill)
    drawText(
        textLayoutResult = text,
        color = color,
        topLeft = Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f),
    )
}

private fun DrawScope.drawNode(
    node: NodeDraw,
    /** The ring's level, eased towards [NodeDraw.levelPercent]; null for no ring. */
    level: Float?,
    center: Offset,
    scene: BoardScene,
    strokes: BoardStrokes,
    selected: Boolean,
    overlay: BoardOverlay,
    pendingPort: PortRef?,
    showLabels: Boolean,
) {
    val alpha = if (node.dimmed) BoardPalette.DIMMED_ALPHA else 1f
    if (node.known) {
        drawCircle(BoardPalette.NodeFill, NODE_RADIUS, center, alpha)
        drawCircle(BoardPalette.NodeStroke, NODE_RADIUS, center, alpha, strokes.nodeOutline)
    } else {
        drawCircle(BoardPalette.NodeFill, NODE_RADIUS, center)
        drawCircle(BoardPalette.Muted, NODE_RADIUS, center, style = strokes.unknownOutline)
        drawCentered(scene.unknownMark, center, BoardPalette.Muted)
    }
    level?.let { percent -> drawLevelRing(center, percent, node.water, strokes) }
    if (node.problem) {
        drawCircle(
            color = BoardPalette.Error,
            radius = NODE_RADIUS + BoardPalette.PROBLEM_RING_GAP,
            center = center,
            style = strokes.problemRing,
        )
    }
    if (selected) {
        drawCircle(
            color = BoardPalette.Accent,
            radius = NODE_RADIUS + BoardPalette.SELECTION_GAP,
            center = center,
            style = strokes.selection,
        )
    }
    node.painter?.let { painter ->
        val icon = BoardPalette.ICON_SIZE
        translate(center.x - icon / 2f, center.y - icon / 2f) {
            with(painter) { draw(Size(icon, icon), alpha = alpha) }
        }
    }
    if (node.problem) {
        val badge = center + Offset(-NODE_RADIUS * BADGE_SHARE, -NODE_RADIUS * BADGE_SHARE)
        drawCircle(BoardPalette.Error, BoardPalette.BADGE_RADIUS, badge)
        drawCentered(scene.problemMark, badge, BoardPalette.OnError, scale = BADGE_TEXT_SCALE)
    }
    drawPorts(node, center, strokes, overlay, pendingPort)
    node.switchLight?.let { on -> drawSwitchLight(center, on, strokes) }
    if (showLabels) drawLabels(node, center, alpha)
}

/** At the node's 3 o'clock, which no socket takes: green with a halo when on, else grey. */
private fun DrawScope.drawSwitchLight(center: Offset, on: Boolean, strokes: BoardStrokes) {
    val at = center + Offset(NODE_RADIUS, 0f)
    val radius = BoardPalette.SWITCH_LIGHT_RADIUS
    if (on) {
        drawCircle(BoardPalette.SwitchOn, radius * SWITCH_HALO_SHARE, at, SWITCH_HALO_ALPHA)
    }
    drawCircle(if (on) BoardPalette.SwitchOn else BoardPalette.SwitchOff, radius, at)
    drawCircle(BoardPalette.PortRim, radius, at, style = strokes.portRim)
}

private const val SWITCH_HALO_SHARE = 1.8f
private const val SWITCH_HALO_ALPHA = 0.35f
private const val GLOW_CORE_ALPHA = 0.55f
private const val GLOW_EDGE_ALPHA = 0.35f

private const val BADGE_SHARE = 0.8f
private const val DIAMOND_DEGREES = 45f
private const val DIAMOND_SHARE = 0.9f
private const val BADGE_TEXT_SCALE = 0.75f

private fun DrawScope.drawLevelRing(
    center: Offset,
    percent: Float,
    water: Boolean,
    strokes: BoardStrokes,
) {
    val radius = NODE_RADIUS + BoardPalette.RING_GAP
    val topLeft = Offset(center.x - radius, center.y - radius)
    val ringSize = Size(radius * 2, radius * 2)
    drawCircle(BoardPalette.RingTrack, radius, center, style = strokes.ring)
    val sweep = 360f * percent.coerceIn(0f, 100f) / 100f
    if (sweep > 0f) {
        drawArc(
            color = if (water) BoardPalette.WaterPillText else BoardPalette.Charge,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = ringSize,
            style = strokes.ring,
        )
    }
}

private fun DrawScope.drawPorts(
    node: NodeDraw,
    center: Offset,
    strokes: BoardStrokes,
    overlay: BoardOverlay,
    pendingPort: PortRef?,
) {
    val half = PORT_SIZE / 2f
    val ports = node.ports
    for (i in ports.indices) {
        val port = ports[i]
        val at = center + port.offset
        if (port.ref in overlay.lit || port.ref == overlay.hover || port.ref == pendingPort) {
            val alpha = if (port.ref == overlay.hover || port.ref == pendingPort) 0.6f else 0.25f
            drawCircle(BoardPalette.Accent, BoardPalette.PORT_LIT_RADIUS, at, alpha)
            drawCircle(
                color = BoardPalette.Accent,
                radius = BoardPalette.PORT_LIT_RADIUS,
                center = at,
                style = strokes.selection,
            )
        }
        when (port.role) {
            PortRole.WATER -> {
                drawCircle(BoardPalette.WaterPort, half, at)
                drawCircle(BoardPalette.PortRim, half, at, style = strokes.portRim)
            }
            PortRole.POWER -> {
                val topLeft = Offset(at.x - half, at.y - half)
                val portSize = Size(PORT_SIZE, PORT_SIZE)
                drawRect(BoardPalette.PowerPort, topLeft, portSize)
                drawRect(BoardPalette.PortRim, topLeft, portSize, style = strokes.portRim)
            }
            // Items, not power or water: an orange hexagon (spec B4).
            PortRole.INDUSTRIAL -> translate(at.x, at.y) {
                drawPath(strokes.hexagon, BoardPalette.IndustrialPort)
                drawPath(strokes.hexagon, BoardPalette.PortRim, style = strokes.portRim)
            }
            // A trigger or a status: a diamond, so the shape tells it as well as the colour.
            PortRole.TRIGGER, PortRole.STATUS -> rotate(DIAMOND_DEGREES, pivot = at) {
                val side = PORT_SIZE * DIAMOND_SHARE
                val topLeft = Offset(at.x - side / 2f, at.y - side / 2f)
                drawRect(BoardPalette.SignalPort, topLeft, Size(side, side))
                drawRect(BoardPalette.PortRim, topLeft, Size(side, side), style = strokes.portRim)
            }
        }
    }
}

private fun DrawScope.drawLabels(node: NodeDraw, center: Offset, alpha: Float) {
    val ringRoom = if (node.levelPercent != null) {
        BoardPalette.RING_GAP + BoardPalette.RING_WIDTH
    } else {
        0f
    }
    var top = center.y + NODE_RADIUS + ringRoom + BoardPalette.LABEL_GAP
    val backdrop = labelBackdrop(center, top, node.label.size, node.value?.size)
    drawRoundRect(
        color = BoardPalette.Background,
        topLeft = backdrop.topLeft,
        size = backdrop.size,
        cornerRadius = CornerRadius(BoardPalette.LABEL_BACKDROP_CORNER),
        alpha = alpha * BoardPalette.LABEL_BACKDROP_ALPHA,
    )
    drawText(
        textLayoutResult = node.label,
        topLeft = Offset(center.x - node.label.size.width / 2f, top),
        alpha = alpha,
    )
    val value = node.value ?: return
    top += node.label.size.height
    drawText(
        textLayoutResult = value,
        topLeft = Offset(center.x - value.size.width / 2f, top),
        alpha = alpha,
    )
}

private fun DrawScope.drawCentered(
    text: TextLayoutResult,
    center: Offset,
    color: Color,
    scale: Float = 1f,
) {
    val width = text.size.width.toFloat()
    val height = text.size.height.toFloat()
    withTransform({ scale(scale, scale, pivot = center) }) {
        drawText(
            textLayoutResult = text,
            color = color,
            topLeft = Offset(center.x - width / 2f, center.y - height / 2f),
        )
    }
}

/** The connection being dragged: a dashed curve from its port to the finger. */
private fun DrawScope.drawConnectLine(
    overlay: BoardOverlay,
    strokes: BoardStrokes,
    scratch: Path,
) {
    val from = overlay.connectFrom ?: return
    val to = overlay.connectTo ?: return
    scratch.trace(if (overlay.connectFromInput) wireCurve(to, from) else wireCurve(from, to))
    drawPath(scratch, BoardPalette.WireOutline, style = strokes.wireOutline)
    drawPath(scratch, BoardPalette.Accent, style = strokes.connect)
}
