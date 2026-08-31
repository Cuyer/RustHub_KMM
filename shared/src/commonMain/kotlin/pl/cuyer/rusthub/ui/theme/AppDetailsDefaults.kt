package pl.cuyer.rusthub.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Content padding for a detail page's scrolling list.
 *
 * Deliberately carries no window inset. Every caller renders inside a Scaffold
 * whose body already applies and then consumes `innerPadding`, so the system
 * bar is accounted for before this is reached. The bottom edge used to add
 * `WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()` on top
 * of that, which double-counted it: `asPaddingValues()` reads the *raw* window
 * inset and is blind to `consumeWindowInsets`, unlike the `windowInsetsPadding`
 * family. The result was a dead strip one navigation-bar tall - up to ~48dp on
 * 3-button navigation - below the last row of all twelve detail pages, which no
 * amount of scrolling could reach. If a caller ever needs the inset itself,
 * take it from its own Scaffold's `innerPadding`, not from a raw read here.
 *
 * Horizontal padding stays at zero so list rows keep their edge-to-edge bleed;
 * cutout avoidance belongs on the container, not on each list's content.
 */
@Composable
fun appDetailsContentPadding(
    top: Dp = spacing.medium,
    bottom: Dp = spacing.medium,
) = PaddingValues(
    top = top,
    bottom = bottom,
    start = 0.dp,
    end = 0.dp,
)
