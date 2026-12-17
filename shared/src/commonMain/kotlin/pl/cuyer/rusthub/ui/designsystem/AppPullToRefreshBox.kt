package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.ui.testing.TestTags

/**
 * App-standard pull-to-refresh container: the Expressive shape-morphing
 * [PullToRefreshDefaults.LoadingIndicator] instead of the classic arrow
 * spinner, plus a haptic tick when the refresh triggers.
 *
 * A COLLAPSING TOP BAR'S CONNECTION GOES IN [appBarNestedScroll], NOT ON THE
 * SCAFFOLD ABOVE THIS BOX. Until this parameter existed every screen that
 * stacks the two put `Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)`
 * on its Scaffold — one ancestor too high — and the pull gesture then won two
 * exchanges it should have lost.
 *
 * Nested scroll consults connections outermost-first for `onPreScroll` and
 * innermost-first for `onPostScroll` (NestedScrollNode.kt), and the two
 * gestures a details screen stacks live on opposite halves of that exchange.
 * `ExitUntilCollapsedScrollBehavior` returns `Offset.Zero` from `onPreScroll`
 * for any downward delta, so its ONLY path back to expanded is `onPostScroll`'s
 * `available.y > 0` branch — while `PullToRefreshModifierNode.onPostScroll`
 * consumes ALL of that leftover during a user drag. With the connection on the
 * Scaffold the pull node sat closer to the list and took every downward pixel:
 * scrolling to the bottom and back to the top left the bar stuck collapsed and
 * grew the indicator instead, and past the threshold fired a refresh nobody
 * asked for. A page too short to scroll never handed the list anything to
 * consume, so the whole drag became a pull and the bar never moved at all.
 *
 * Inside this box the bar is paid first on the way down and the indicator only
 * starts once the bar is fully expanded; on the way up the pull node — now the
 * outer one — consumes nothing while the indicator is retracted, so the bar
 * still collapses on `onPreScroll` exactly as before.
 *
 * A pre-built [Modifier] rather than a `TopAppBarScrollBehavior` parameter: the
 * behavior's type is unstable and this composable's skippability must not hang
 * on it. Build it once with
 * `remember(scrollBehavior) { Modifier.nestedScroll(scrollBehavior.nestedScrollConnection) }`.
 *
 * Screens whose bar is a `SearchBarScrollBehavior` need none of this and pass
 * nothing: `EnterAlwaysSearchBarScrollBehavior.onPreScroll` handles BOTH
 * directions, so its connection re-reveals the bar from the outermost slot
 * before the pull node is ever offered the delta.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    appBarNestedScroll: Modifier = Modifier,
    /**
     * Inset for the indicator. The list screens draw their chrome over the top of this box
     * (see `Modifier.listChrome`), so the indicator is pushed below it rather than appearing
     * under the search bar.
     */
    indicatorPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            onRefresh()
        },
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(indicatorPadding)
                    .then(
                        if (isRefreshing) {
                            Modifier.testTag(TestTags.PULL_REFRESH_INDICATOR)
                        } else {
                            Modifier
                        }
                    ),
            )
        },
    ) {
        // `fillMaxSize` so this wrapper is the same box the content used to
        // align against: RaidDetailScreen centres its list with
        // `align(Alignment.TopCenter)` and a wrap-content wrapper would have
        // made that a no-op and left the list hard against the start edge.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(appBarNestedScroll),
            content = content,
        )
    }
}
