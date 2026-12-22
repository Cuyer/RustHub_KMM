package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The chrome above a list - the search bar, the filter chips, on the server list the
 * force-wipe card - rides on the list's own scroll position: it scrolls away with the rows and
 * comes back only when the rows do, exactly like a header row of the list itself.
 *
 * It used to be Material's enter-always search bar behaviour, which is written for a 64 dp bar
 * and was carrying up to 280 dp here. Enter-always takes every scroll delta *before* the list in
 * both directions, so the rows froze for the first quarter-screen of every drag while the chrome
 * slid, and any small reversal deep in the list dragged the whole block back in over the rows.
 * On iOS, with its long flings and rubber-band reversals, that read as the list fighting its
 * header. This is the pattern iOS Settings and Contacts use for a search field, and on Android
 * a header that scrolls with its list is plain Material.
 *
 * Mechanics, chosen so nothing here can drift from the list:
 *  * the list opens with a [listChromeSpacer] the height of the chrome, so while that spacer is
 *    the first visible item its scroll offset IS the chrome's travel; once any real row leads,
 *    the chrome is fully away;
 *  * that reading happens in the draw phase ([graphicsLayer]), so a scroll frame recomposes and
 *    relays out nothing - the chrome keeps its measured height in the Scaffold's top-bar slot
 *    and only translates over the content;
 *  * a drag that starts on the chrome scrolls the list through the same [LazyListState], so the
 *    force-wipe card and the chip row are as scrollable as the rows under them.
 *
 * There is no nested-scroll connection, no consumption to get right, and no settle: the chrome
 * rests wherever the list rests, and a programmatic scroll to the top (the FAB, a new search)
 * brings it back glued to the rows.
 *
 * @param listState the state of the list the chrome belongs to, or null while the screen shows
 *   a skeleton, an error or an empty state, in which case the chrome stays put.
 * @param overscrollEffect the effect the list draws its overscroll with, so a chrome-started drag
 *   past the top bounces the list the way a row-started one does. Null keeps it inert.
 */
@Composable
fun Modifier.listChrome(
    listState: LazyListState?,
    overscrollEffect: OverscrollEffect? = null,
): Modifier {
    val height = remember { mutableFloatStateOf(0f) }
    val flingBehavior = ScrollableDefaults.flingBehavior()
    return this
        .onSizeChanged { height.floatValue = it.height.toFloat() }
        .graphicsLayer {
            translationY = when {
                listState == null -> 0f
                listState.firstVisibleItemIndex == 0 ->
                    -listState.firstVisibleItemScrollOffset.toFloat()
                        .coerceAtMost(height.floatValue)
                else -> -height.floatValue
            }
        }
        .then(
            if (listState != null) {
                Modifier.scrollable(
                    state = listState,
                    orientation = Orientation.Vertical,
                    overscrollEffect = overscrollEffect,
                    // The same mapping the list applies to its own drags: a finger moves
                    // the content, not the viewport.
                    reverseDirection = true,
                    flingBehavior = flingBehavior,
                )
            } else {
                Modifier
            },
        )
}

/**
 * The list's first item: an empty row exactly as tall as the chrome that [listChrome] draws over
 * the list, so the rows start below the chrome at rest and its offset can be read back as the
 * chrome's travel. Pass the Scaffold's `innerPadding.calculateTopPadding()`, which is the chrome's
 * measured height.
 */
fun LazyListScope.listChromeSpacer(height: Dp) {
    item(key = ListChromeSpacerKey, contentType = ListChromeSpacerKey) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        )
    }
}

private const val ListChromeSpacerKey = "list-chrome"

/**
 * Keeps the clock readable on a screen whose chrome scrolls away with its rows. Once the chrome
 * is gone the rows run under the status bar, and its text sat on whatever was passing: a card's
 * title, a picture. A band of the page's own colour covers the status bar and fades out along
 * its lower edge, so a row dissolves into the page rather than being cut along a line.
 *
 * For the screen's Scaffold: the band is drawn over the rows and the chrome alike. At rest it
 * lies on the app bar, which has the same colour, and ends where the search bar begins.
 */
@Composable
fun Modifier.statusBarProtection(): Modifier {
    val statusBars = WindowInsets.statusBars
    val page = MaterialTheme.colorScheme.surface
    return drawWithCache {
        val bandHeight = statusBars.getTop(this).toFloat()
        val band = Brush.verticalGradient(
            colors = listOf(page, page.copy(alpha = 0f)),
            startY = bandHeight - StatusBarFade.toPx(),
            endY = bandHeight,
        )
        onDrawWithContent {
            drawContent()
            drawRect(brush = band, size = size.copy(height = bandHeight))
        }
    }
}

private val StatusBarFade = 8.dp
