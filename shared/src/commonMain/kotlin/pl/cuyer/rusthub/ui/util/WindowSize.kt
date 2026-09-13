package pl.cuyer.rusthub.ui.util

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable

/**
 * Window size class without an Activity in the signature: the CMP artifact is a
 * passthrough to androidx on Android, where calculateWindowSizeClass still
 * demands one — iOS has the zero-arg variant.
 */
@Composable
expect fun rememberWindowSizeClass(): WindowSizeClass

/**
 * A window too short to stack chrome in: every phone on its side, and a
 * split-screen slice. Compact height is under 480 dp, and a Pixel 9 Pro in
 * landscape is 427 dp, of which a bottom bar, a banner and a medium top bar
 * used to take everything but 31 dp. Screens read this to pick the small top
 * bar, drop identity bands, and put the ad beside its control instead of above
 * it; the shell reads it to swap the bottom bar for a rail and to keep the
 * list-detail layout to one pane.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberIsShortWindow(): Boolean =
    rememberWindowSizeClass().heightSizeClass == WindowHeightSizeClass.Compact

/**
 * Whether the list-detail layout shows both panes at once. Width alone used to
 * decide this, which made a landscape phone a tablet: two panes in a window
 * whose height held one row. Two panes need the width AND a height that can
 * carry a detail pane's bar, tabs and content, so a short window stays single
 * pane however wide it is. Everything that keys on "both ends are on screen"
 * (shared-element transitions, the selected-row highlight) must read this,
 * never the width class directly, or it disagrees with the shell.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberIsTwoPane(): Boolean {
    val sizeClass = rememberWindowSizeClass()
    return sizeClass.widthSizeClass >= WindowWidthSizeClass.Expanded &&
        sizeClass.heightSizeClass != WindowHeightSizeClass.Compact
}

/**
 * Whether the window is wide enough for two columns of content side by side:
 * expanded width, whatever the height. A phone on its side qualifies, and it
 * is exactly where a single 720 dp column of form fields left half the width
 * empty while the fields scrolled under the ad. Distinct from
 * [rememberIsTwoPane], which is about the navigation scene and needs height.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberIsWideWindow(): Boolean =
    rememberWindowSizeClass().widthSizeClass >= WindowWidthSizeClass.Expanded
