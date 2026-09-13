package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.ui.util.prefersReducedMotion

/**
 * The app's one entrance: content fades in on the effects spring while it settles up into
 * place on the spatial spring, from [RiseInDistance] below. Applied once, at the moment
 * something arrives - the rows of a list, the sections of a details page - and never to a
 * surface that is merely being recomposed. A reader who asked the OS for less motion gets the
 * fade alone: the arrival stays legible, nothing travels.
 *
 * Draw phase only while it runs: both values are read in the layer block, so an entrance never
 * recomposes what it is applied to. Once settled the layer is dropped altogether - a list row
 * or a pager page is on the scroll hot path, and an identity layer is still a layer.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.riseIn(
    delayMillis: Int = 0,
    distance: Dp = RiseInDistance,
): Modifier {
    val reduceMotion = prefersReducedMotion()
    val alphaSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val riseSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val alpha = remember { Animatable(0f) }
    // 1 = the full distance below its place, 0 = settled.
    val rise = remember { Animatable(if (reduceMotion) 0f else 1f) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        val fade = launch { alpha.animateTo(1f, alphaSpec) }
        if (!reduceMotion) rise.animateTo(0f, riseSpec)
        fade.join()
        settled = true
    }
    if (settled) return this
    val distancePx = with(LocalDensity.current) { distance.toPx() }
    return graphicsLayer {
        this.alpha = alpha.value
        translationY = rise.value * distancePx
    }
}

/**
 * The moment a list's rows first appeared. Rows composed while the list is still arriving -
 * within [ListEntranceWindow] of this mark - rise in one after another; rows composed later,
 * because the reader scrolled, are laid out plainly. Without the window every row entering the
 * viewport would animate, which is the scroll hot path and the wrong moment.
 */
@Stable
class ListEntrance internal constructor(private val startedAt: TimeMark) {
    internal fun admits(): Boolean = startedAt.elapsedNow() < ListEntranceWindow
}

/**
 * Created once per arrival of the rows, so remember it inside the composition that holds them.
 * Returns null when the rows are not arriving (a warm return to the screen), in which case
 * [listRowEntrance] is a no-op.
 */
fun listEntranceNow(enabled: Boolean): ListEntrance? =
    if (enabled) ListEntrance(TimeSource.Monotonic.markNow()) else null

/**
 * A list row's share of the arrival: [riseIn] with a stagger of [ListEntranceStepMillis] per
 * row, capped at [ListEntranceMaxStaggered] rows so the last visible row is never waiting on a
 * queue. A row is admitted once, on its first composition, and a row that arrives outside the
 * window (scrolling) or under reduced motion keeps this modifier inert. The list-level crossfade
 * from the skeleton already carries the state change for those readers; the stagger is the
 * flourish, and the flourish is what the setting asks to drop.
 */
@Composable
fun Modifier.listRowEntrance(entrance: ListEntrance?, index: Int): Modifier {
    val reduceMotion = prefersReducedMotion()
    val admitted = remember(entrance) { !reduceMotion && entrance?.admits() == true }
    return if (admitted) {
        riseIn(delayMillis = min(index, ListEntranceMaxStaggered) * ListEntranceStepMillis)
    } else {
        this
    }
}

val RiseInDistance: Dp = 12.dp
private val ListEntranceWindow = 700.milliseconds
private const val ListEntranceStepMillis = 28
private const val ListEntranceMaxStaggered = 7
