package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.ui.theme.spacing

/** The widest a single-pane list row grows; a wider window centres the column. */
val SinglePaneListMaxWidth = 720.dp

/**
 * The shell every server list shares: pull to refresh, and a crossfade between the loading
 * placeholders, the error and empty messages, and the list itself.
 *
 * The list's chrome sits in the Scaffold's top-bar slot at its full height and slides over this
 * box (see Modifier.listChrome), so nothing here is padded below it: each list opens with a
 * [chromeHeight] spacer instead, and the pull indicator is pushed under the chrome rather than
 * appearing beneath the search bar.
 *
 * @param listTestTag tags every LazyColumn this creates; the [content] slot's list carries it too.
 * @param empty the empty state's message, centred in the part of the viewport the chrome does not
 *   cover. It is composed afresh each time the list turns empty and stays composed while it fades
 *   out, so it should capture anything that may change meanwhile.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ServerListStates(
    contentState: ListContentState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    pullToRefreshState: PullToRefreshState,
    chromeHeight: Dp,
    listTestTag: String,
    empty: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AppPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicatorPadding = PaddingValues(top = chromeHeight),
        // No list tag here: the LazyColumns below each carry it, and tagging this
        // outer Box too gave UIAutomator two matches for By.res(SERVER_LIST).
        // Resolving to this one - which does not scroll - turns the benchmark's
        // scroll into a silent no-op and bakes a useless baseline profile.
        modifier = modifier,
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ServerContentTransition"
        ) { state ->
            when (state) {
                ListContentState.Loading -> ListLoadingContent(
                    chromeHeight = chromeHeight,
                    listTestTag = listTestTag,
                )
                ListContentState.Error -> ListErrorContent(
                    chromeHeight = chromeHeight,
                    listTestTag = listTestTag,
                    onRetry = onRefresh,
                )
                ListContentState.Empty -> ListEmptyContent(
                    chromeHeight = chromeHeight,
                    listTestTag = listTestTag,
                    message = empty,
                )
                ListContentState.Content -> content()
            }
        }
    }
}

@Composable
private fun ListLoadingContent(chromeHeight: Dp, listTestTag: String) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(listTestTag),
        // No window inset here, in this list or its siblings. The pull-to-
        // refresh box above already applies and consumes the Scaffold's
        // innerPadding, and `asPaddingValues()` reads the *raw* inset - it is
        // blind to `consumeWindowInsets`, both the local one and NavigationRoot's
        // - so adding it again put a dead nav-bar-tall strip under the last row.
        // `safeDrawing` also includes the soft keyboard, and both these screens
        // host a search field: focusing search inflated the list's bottom padding
        // by a keyboard height and collapsed it again on dismiss.
        contentPadding = PaddingValues(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        listChromeSpacer(chromeHeight)
        items(
            count = 6,
            key = { it },
            contentType = { "shimmer" }
        ) {
            ServerListItemShimmer(
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@Composable
private fun ListEmptyContent(
    chromeHeight: Dp,
    listTestTag: String,
    message: @Composable () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(listTestTag),
        contentPadding = PaddingValues(bottom = spacing.medium),
    ) {
        listChromeSpacer(chromeHeight)
        item(key = "empty", contentType = "empty") {
            // Viewport-tall so the message sits at rest, inset at the bottom by
            // the chrome's height so it is centred in the part of the viewport
            // the chrome does not cover.
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(bottom = chromeHeight),
                contentAlignment = Alignment.Center,
            ) {
                message()
            }
        }
    }
}

@Composable
private fun ListErrorContent(chromeHeight: Dp, listTestTag: String, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(listTestTag),
        contentPadding = PaddingValues(bottom = spacing.medium),
    ) {
        listChromeSpacer(chromeHeight)
        item(key = "error", contentType = "error") {
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(bottom = chromeHeight),
                contentAlignment = Alignment.Center,
            ) {
                ListStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops),
                    actionLabel = stringResource(SharedRes.strings.refresh),
                    onAction = onRetry,
                )
            }
        }
    }
}
