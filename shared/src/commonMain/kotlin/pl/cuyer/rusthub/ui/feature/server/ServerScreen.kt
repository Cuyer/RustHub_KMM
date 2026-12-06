package pl.cuyer.rusthub.ui.feature.server

import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import pl.cuyer.rusthub.ui.util.ReportFirstDrawWhen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.key
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import pl.cuyer.rusthub.ui.util.prefersReducedMotion
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.paging.LoadState
import dev.icerock.moko.permissions.PermissionsController
import org.koin.compose.koinInject
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.browse_all_servers
import pl.cuyer.rusthub.copy_ips
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.favourites
import pl.cuyer.rusthub.force_wipe
import pl.cuyer.rusthub.force_wipe_remind_me
import pl.cuyer.rusthub.force_wipe_reminder_on
import pl.cuyer.rusthub.no_followed_servers
import pl.cuyer.rusthub.no_servers_available
import pl.cuyer.rusthub.no_servers_available_offline
import pl.cuyer.rusthub.offline_cached_servers_info
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.scroll_to_top
import pl.cuyer.rusthub.wiping_soon
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.FilterBottomSheet
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.ListAppendState
import pl.cuyer.rusthub.ui.designsystem.ListContentState
import pl.cuyer.rusthub.ui.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.ui.designsystem.ServerListItem
import pl.cuyer.rusthub.ui.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.ListEntrance
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.listChrome
import pl.cuyer.rusthub.ui.designsystem.listChromeSpacer
import pl.cuyer.rusthub.ui.designsystem.listEntranceNow
import pl.cuyer.rusthub.ui.designsystem.listRowEntrance
import pl.cuyer.rusthub.ui.designsystem.rememberDisplayedListContentState
import pl.cuyer.rusthub.ui.designsystem.rememberPagerSwapGhostRows
import pl.cuyer.rusthub.ui.designsystem.resolveListAppendState
import pl.cuyer.rusthub.ui.designsystem.resolveListContentState
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.appElevatedCardColors
import pl.cuyer.rusthub.ui.theme.appElevatedCardElevation
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.ObserveAppLanguage
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.ui.util.isAutomatedRun
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.presentation.features.server.ForceWipeUi
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.features.server.ServerState
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.ServerListItemUi

private val SinglePaneListMaxWidth = 720.dp

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerScreen(
    state: State<ServerState>,
    onAction: (ServerAction) -> Unit,
    pagedList: LazyPagingItems<ServerListItemUi>,
    /** The PC | Console switch, under the search bar; null while console is switched off. */
    platformSwitch: (@Composable () -> Unit)? = null,
) {
    val searchQueries by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedFilter by remember(state) { derivedStateOf { state.value.selectedFilter } }
    val wipingSoonActive by remember(state) { derivedStateOf { state.value.wipingSoonActive } }
    // "Wiping soon" outranks the tabs, so an empty result while it is on is not
    // an empty follow list.
    val isFollowingFilter by remember(state) {
        derivedStateOf {
            !state.value.wipingSoonActive && state.value.selectedFilter == ServerFilter.FAVOURITES
        }
    }
    val activeFiltersCount by remember(state) { derivedStateOf { state.value.activeFiltersCount } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val filters by remember(state) { derivedStateOf { state.value.filters } }
    val isLoadingFilters by remember(state) { derivedStateOf { state.value.isLoadingFilters } }
    val resultCount by remember(state) { derivedStateOf { state.value.resultCount } }
    val scrollToIndex by remember(state) { derivedStateOf { state.value.scrollToIndex } }
    val forceWipe by remember(state) { derivedStateOf { state.value.forceWipe } }
    val forceWipeReminderArmed by remember(state) {
        derivedStateOf { state.value.forceWipeReminderArmed }
    }
    val wipeAlertPrompt by remember(state) { derivedStateOf { state.value.wipeAlertPrompt } }
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState()
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    // Shared by the list and the chrome over it, so a drag that starts on the
    // force-wipe card bounces the rows on iOS exactly as one that starts on a row.
    val overscrollEffect = rememberOverscrollEffect()
    val pullToRefreshState = rememberPullToRefreshState()
    var showScrollToTopFab by remember { mutableStateOf(false) }

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > 0
        }
            .distinctUntilChanged()
            .collect { showScrollToTopFab = it }
    }

    val appendState = remember(pagedList) {
        derivedStateOf { resolveListAppendState(pagedList.loadState.append) }
    }
    val onRetryAppend = remember(pagedList) { { pagedList.retry() } }
    val refreshError by remember(pagedList) {
        derivedStateOf { (pagedList.loadState.refresh as? LoadState.Error)?.error }
    }
    val contentState by remember(pagedList) {
        derivedStateOf {
            val loadState = pagedList.loadState
            resolveListContentState(
                itemCount = pagedList.itemCount,
                refresh = loadState.refresh,
                append = loadState.append,
            )
        }
    }
    // Filter toggles rebuild the Pager; without the grace period every toggle
    // crossfaded the list to the shimmer skeleton and back — the flash. The
    // generation key is what the Pager itself is rebuilt from, so a swap
    // re-arms the grace even when the raw state reads Empty on both sides.
    // Read through derivedStateOf, not a raw `state.value`: a bare read here
    // subscribes this whole scope to every ServerState emission and quietly
    // undoes the twelve slices above, recomposing the Scaffold, top bar and FAB
    // on every unrelated tick.
    val listGeneration by remember(state) {
        derivedStateOf {
            Triple(
                state.value.selectedFilter,
                state.value.wipingSoonActive,
                state.value.query,
            )
        }
    }
    val displayedContentState = rememberDisplayedListContentState(contentState, listGeneration)
    // The rows rise in once, on the app's first paint - straight from the cache
    // on most launches, after the skeleton on a cold one. Saveable so a return
    // from server details or from another tab, which recomposes the list with
    // its rows already there, restores the consumed flag and does not stage the
    // arrival again.
    var pendingEntrance by rememberSaveable { mutableStateOf(true) }
    // The chrome rides on the rows while there are rows; over a skeleton, an
    // error or an empty state it stays put.
    val chromeModifier = Modifier.listChrome(
        listState = lazyListState.takeIf { displayedContentState == ListContentState.Content },
        overscrollEffect = overscrollEffect,
    )
    // TTFD: the server list is the start destination, so "first rows (or a terminal
    // empty/error state) are on screen" is when the app is actually usable. Combined with
    // MainActivity's startup condition, this is what reportFullyDrawn waits for — and what
    // StartupTimingMetric reports as timeToFullDisplay.
    ReportFirstDrawWhen { displayedContentState != ListContentState.Loading }
    val currentOnAction by rememberUpdatedState(onAction)
    val onRefresh = remember { { currentOnAction(ServerAction.OnRefresh) } }
    val onDismissSheet = remember {
        {
            showSheet = false
            currentOnAction(ServerAction.OnFilterSheetClosed)
        }
    }
    val onForceWipeReminderToggle = remember {
        { currentOnAction(ServerAction.OnForceWipeReminderToggle) }
    }

    // The list is where the first follow happens, so the OS permission is
    // asked from here too; moko needs the controller bound to the Activity
    // before that call, exactly as the detail screen and Settings bind it.
    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)
    // Notification access can be revoked in system settings while the app is
    // away; the bell on the countdown card re-reads it on the way back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentOnAction(ServerAction.OnResume)
    }
    // A screenshot or profile run must never stall on a sheet: answered as
    // "Not now" the moment it would appear, which also records it as asked.
    val automatedRun = isAutomatedRun()
    LaunchedEffect(wipeAlertPrompt, automatedRun) {
        if (automatedRun && wipeAlertPrompt != null) {
            currentOnAction(ServerAction.OnDismissWipeAlertPrompt)
        }
    }
    if (!automatedRun) {
        wipeAlertPrompt?.let { prompt ->
            WipeAlertPromptSheet(
                serverName = prompt.serverName,
                onAllow = { currentOnAction(ServerAction.OnAcceptWipeAlertPrompt) },
                onNotNow = { currentOnAction(ServerAction.OnDismissWipeAlertPrompt) },
            )
        }
    }
    val onLongServerClick = remember {
        { ipAddress: String? -> currentOnAction(ServerAction.OnLongServerClick(ipAddress)) }
    }
    val onServerClick = remember {
        { id: Long, name: String -> currentOnAction(ServerAction.OnServerClick(id, name)) }
    }
    val onToggleFollow = remember {
        { id: Long, name: String, isFollowing: Boolean ->
            currentOnAction(ServerAction.OnToggleFollow(id, name, isFollowing))
        }
    }
    val onContentAction = remember { { action: ServerAction -> currentOnAction(action) } }

    ObserveAppLanguage { language ->
        currentOnAction(ServerAction.OnLanguageChange(language))
    }

    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(ServerAction.OnError(it)) }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            // Item 0 is the chrome spacer, so the top of the list is also the
            // search bar fully back in place.
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            currentOnAction(ServerAction.OnScrollConsumed)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            ListScreenScrollToTopFab(
                visible = showScrollToTopFab,
                onClick = {
                    coroutineScope.launch { lazyListState.animateScrollToItem(0) }
                },
                contentDescription = stringResource(SharedRes.strings.scroll_to_top),
            )
        },
        topBar = {
            ServerScreenTopBar(
                modifier = chromeModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueries,
                selectedFilter = selectedFilter,
                wipingSoonActive = wipingSoonActive,
                activeFiltersCount = activeFiltersCount,
                isConnected = isConnected,
                forceWipe = forceWipe,
                forceWipeReminderArmed = forceWipeReminderArmed,
                onForceWipeReminderToggle = onForceWipeReminderToggle,
                onSearchTriggered = {
                    onAction(ServerAction.OnSearch(textFieldState.text.toString()))
                },
                onOpenFilters = {
                    showSheet = true
                    onAction(ServerAction.OnFilterSheetOpened)
                },
                onDelete = {
                    if (it.isBlank()) onAction(ServerAction.DeleteSearchQueries)
                    else onAction(ServerAction.DeleteSearchQueryByQuery(it))
                },
                onClearSearchQuery = { onAction(ServerAction.OnClearSearchQuery) },
                onSelectedFilterChange = { onAction(ServerAction.OnFilterChange(it)) },
                onWipingSoonSelected = { onAction(ServerAction.OnWipingSoonSelected) },
                platformSwitch = platformSwitch,
            )
        },
    ) { innerPadding ->
        ServerScreenContent(
            innerPadding = innerPadding,
            pullToRefreshState = pullToRefreshState,
            contentState = displayedContentState,
            isConnected = isConnected,
            isFollowingFilter = isFollowingFilter,
            isRefreshing = isRefreshing,
            showSheet = showSheet,
            filters = filters,
            isLoadingFilters = isLoadingFilters,
            resultCount = resultCount,
            onRefresh = onRefresh,
            onDismissSheet = onDismissSheet,
            onAction = onContentAction,
            pagedContent = { chromeHeight ->
                // Keyless on purpose: the arrival is staged from this
                // composition's first frame, and the flag flipping below must
                // not stage it again.
                val entrance = remember { listEntranceNow(enabled = pendingEntrance) }
                LaunchedEffect(Unit) { pendingEntrance = false }
                // While a Pager rebuild (filter/search change) has emptied the
                // live list, the previous rows keep rendering through these
                // accessors so the list never blanks between generations.
                val ghostRows = rememberPagerSwapGhostRows(pagedList)
                val peekServerItem = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList.peek(index) }.getOrNull()
                    }
                }
                val getServerItem = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList[index] }.getOrNull()
                    }
                }
                ServerPagedListContent(
                    itemCount = ghostRows?.size ?: pagedList.itemCount,
                    appendState = appendState,
                    onRetryAppend = onRetryAppend,
                    peekItem = peekServerItem,
                    getItem = getServerItem,
                    lazyListState = lazyListState,
                    overscrollEffect = overscrollEffect,
                    chromeHeight = chromeHeight,
                    entrance = entrance,
                    onServerLongClick = onLongServerClick,
                    onServerClick = onServerClick,
                    onToggleFollow = onToggleFollow
                )
            },
        )
    }
}

@Composable
private fun ServerScreenTopBar(
    textFieldState: TextFieldState,
    searchQueryUi: ImmutableList<SearchQueryUi>,
    selectedFilter: ServerFilter,
    wipingSoonActive: Boolean,
    activeFiltersCount: Int,
    isConnected: Boolean,
    forceWipe: ForceWipeUi?,
    forceWipeReminderArmed: Boolean?,
    onForceWipeReminderToggle: () -> Unit,
    onSearchTriggered: () -> Unit,
    onOpenFilters: () -> Unit,
    onDelete: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onSelectedFilterChange: (ServerFilter) -> Unit,
    onWipingSoonSelected: () -> Unit,
    platformSwitch: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        RustSearchBarTopAppBar(
            textFieldState = textFieldState,
            onSearchTriggered = onSearchTriggered,
            onOpenFilters = onOpenFilters,
            searchQueryUi = searchQueryUi,
            onDelete = onDelete,
            onClearSearchQuery = onClearSearchQuery,
            showFiltersIcon = true,
            activeFiltersCount = activeFiltersCount,
        )
        platformSwitch?.invoke()
        forceWipe?.let {
            ForceWipeCard(
                forceWipe = it,
                reminderArmed = forceWipeReminderArmed,
                onToggleReminder = onForceWipeReminderToggle,
                modifier = Modifier.padding(
                    horizontal = spacing.xmedium,
                    vertical = spacing.small,
                )
            )
        }
        ServerFilterChips(
            selected = selectedFilter,
            wipingSoonActive = wipingSoonActive,
            onSelectedChange = onSelectedFilterChange,
            onWipingSoonSelected = onWipingSoonSelected,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        OfflineCachedBanner(
            visible = !isConnected,
            text = stringResource(SharedRes.strings.offline_cached_servers_info),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ServerScreenContent(
    innerPadding: PaddingValues,
    pullToRefreshState: PullToRefreshState,
    contentState: ListContentState,
    isConnected: Boolean,
    isFollowingFilter: Boolean,
    isRefreshing: Boolean,
    showSheet: Boolean,
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    resultCount: Int?,
    onRefresh: () -> Unit,
    onDismissSheet: () -> Unit,
    onAction: (ServerAction) -> Unit,
    pagedContent: @Composable (chromeHeight: Dp) -> Unit,
) {
    // The chrome sits in the Scaffold's top-bar slot at its full height and
    // slides over this box (see Modifier.listChrome), so the box is not padded
    // below it: each list opens with a spacer this tall instead, and the pull
    // indicator is pushed under the chrome rather than appearing beneath the
    // search bar. Read here, in composition, because the height only changes
    // when the chrome's content does (the force-wipe card arriving, the offline
    // banner), never per frame.
    val chromeHeight = innerPadding.calculateTopPadding()
    AppPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicatorPadding = PaddingValues(top = chromeHeight),
        // No SERVER_LIST tag here: the four LazyColumns below each carry it, and
        // tagging this outer Box too gave UIAutomator two matches for
        // By.res(SERVER_LIST). Resolving to this one - which does not scroll -
        // turns the benchmark's scroll into a silent no-op and bakes a useless
        // baseline profile.
        modifier = Modifier
            .padding(bottom = innerPadding.calculateBottomPadding())
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ServerContentTransition"
        ) { state ->
            when (state) {
                ListContentState.Loading -> ServerLoadingContent(chromeHeight = chromeHeight)
                ListContentState.Error -> ServerErrorContent(
                    chromeHeight = chromeHeight,
                    onRetry = onRefresh,
                )
                ListContentState.Empty -> {
                    // AnimatedContent keeps the outgoing branch composed for the
                    // length of the crossfade, and this lambda has its own
                    // composition per target — so reading the live filter here
                    // let a *departing* empty state relabel itself with the
                    // incoming tab's copy. Leaving an empty Favourites tab
                    // therefore flashed "no servers available" over a list that
                    // was about to fill. Captured once, it fades out still
                    // saying what it meant when it appeared.
                    val emptyWasFollowingFilter = remember { isFollowingFilter }
                    val emptyWasConnected = remember { isConnected }
                    ServerEmptyContent(
                        chromeHeight = chromeHeight,
                        isConnected = emptyWasConnected,
                        isFollowingFilter = emptyWasFollowingFilter,
                        onRetry = onRefresh,
                        onBrowseAll = { onAction(ServerAction.OnFilterChange(ServerFilter.ALL)) },
                    )
                }
                ListContentState.Content -> pagedContent(chromeHeight)
            }
        }

        if (showSheet) {
            FilterBottomSheet(
                filters = filters,
                isLoadingFilters = isLoadingFilters,
                resultCount = resultCount,
                onDismiss = onDismissSheet,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun ServerLoadingContent(chromeHeight: Dp) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        // No window inset here, in this list or its three siblings. The pull-to-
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
private fun ServerEmptyContent(
    chromeHeight: Dp,
    isConnected: Boolean,
    isFollowingFilter: Boolean,
    onRetry: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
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
                // An empty followed list is not a failure to load, so "Refresh"
                // is the wrong offer: say what following buys and point at the
                // catalogue to go get one.
                if (isFollowingFilter && isConnected) {
                    ServerStateMessage(
                        icon = "(♥‿♥)",
                        message = stringResource(SharedRes.strings.no_followed_servers),
                        actionLabel = stringResource(SharedRes.strings.browse_all_servers),
                        onAction = onBrowseAll,
                    )
                } else {
                    ServerStateMessage(
                        icon = "( •_•)?",
                        message = if (!isConnected) {
                            stringResource(SharedRes.strings.no_servers_available_offline)
                        } else {
                            stringResource(SharedRes.strings.no_servers_available)
                        },
                        actionLabel = stringResource(SharedRes.strings.refresh),
                        onAction = onRetry,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerErrorContent(chromeHeight: Dp, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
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
                ServerStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops),
                    actionLabel = stringResource(SharedRes.strings.refresh),
                    onAction = onRetry,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerStateMessage(
    icon: String,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .widthIn(max = SinglePaneListMaxWidth)
            .fillMaxWidth()
            .padding(horizontal = spacing.xmedium),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.small, Alignment.CenterVertically)
    ) {
        Text(
            // Decorative kaomoji. Without this a screen reader opens every empty
            // and error state with "left parenthesis, multiplication sign,
            // underscore..." before reaching the message that actually explains
            // what happened.
            modifier = Modifier.clearAndSetSemantics {},
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center
        )
        // Message before button, in both reading orders: the offer only makes
        // sense once you have been told why the screen is empty.
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        AppFilledButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun ServerPagedListContent(
    itemCount: Int,
    appendState: State<ListAppendState>,
    onRetryAppend: () -> Unit,
    peekItem: (Int) -> ServerListItemUi?,
    getItem: (Int) -> ServerListItemUi?,
    lazyListState: LazyListState,
    overscrollEffect: OverscrollEffect?,
    chromeHeight: Dp,
    entrance: ListEntrance?,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit,
    onToggleFollow: (Long, String, Boolean) -> Unit
) {
    // Resolved once, not once per row: this is the scroll hot path.
    val copyIpLabel = stringResource(SharedRes.strings.copy_ips)
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        // 2. Defer inset reading to the layout phase to prevent list recomposition
        contentPadding = PaddingValues(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally,
        overscrollEffect = overscrollEffect,
    ) {
        listChromeSpacer(chromeHeight)
        items(
            count = itemCount,
            key = { itemIndex ->
                val item = if (itemIndex in 0 until itemCount) peekItem(itemIndex) else null
                item?.id?.let { "server-$it" } ?: "server-placeholder-$itemIndex"
            },
            contentType = { itemIndex ->
                if (itemIndex in 0 until itemCount && peekItem(itemIndex) != null) "item" else "placeholder"
            }
        ) { itemIndex ->
            val item = getItem(itemIndex)
            if (item == null) {
                ServerListItemShimmer(
                    modifier = Modifier
                        .widthIn(max = SinglePaneListMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                )
                return@items
            }

            // 3. Memoize lambdas to guarantee ServerListItem can skip recomposition
            val onLongClickHandler = remember(item.serverIp, onServerLongClick) {
                { onServerLongClick(item.serverIp) }
            }
            val onClickHandler = remember(item.id, item.name, onServerClick) {
                { onServerClick(item.id ?: Long.MAX_VALUE, item.name) }
            }
            // Keyed on isFavourite too: the lambda carries the state the toggle
            // is inverting, so a stale one would follow an already-followed row.
            val onToggleFollowHandler = remember(
                item.id, item.name, item.isFavourite, onToggleFollow
            ) {
                item.id?.let { id ->
                    { onToggleFollow(id, item.name, item.isFavourite) }
                }
            }

            ServerListItem(
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .animateItem()
                    .listRowEntrance(entrance, itemIndex)
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.SERVER_LIST_ITEM),
                serverName = item.name,
                flag = item.flag,
                labels = item.labels,
                isVerified = item.isVerified,
                details = item.details,
                isOnline = item.isOnline,
                isFavourite = item.isFavourite,
                onClick = onClickHandler,
                onToggleFollow = onToggleFollowHandler,
                onLongClick = onLongClickHandler,
                // ServerListItem and AppListItem both plumb this through to
                // ListItem, but no call site ever supplied one - so copying the
                // IP was an unlabelled "long press" to TalkBack and Switch
                // Access, i.e. undiscoverable unless you already knew it existed.
                onLongClickLabel = copyIpLabel,
            )
        }
        item(key = "append", contentType = "append") {
            ListAppendFooter(
                appendState = appendState,
                onRetry = onRetryAppend,
                modifier = Modifier.widthIn(max = SinglePaneListMaxWidth)
            )
        }
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerFilterChips(
    selected: ServerFilter,
    wipingSoonActive: Boolean,
    onSelectedChange: (ServerFilter) -> Unit,
    onWipingSoonSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    // "Wiping soon" is a sort, not a tab, but the row reads as one group: while
    // it is on none of the tabs are, and picking a tab turns it off. One
    // connected group (Expressive), three segments; the wipe segment lights in
    // tertiary, the live accent, because it is about what is about to happen.
    fun tabSelected(filter: ServerFilter) = !wipingSoonActive && selected == filter

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SegmentGap),
    ) {
        AppSegment(
            checked = tabSelected(ServerFilter.ALL),
            onClick = { onSelectedChange(ServerFilter.ALL) },
            position = SegmentPosition.LEADING,
        ) {
            Text(stringResource(SharedRes.strings.all))
        }
        AppSegment(
            checked = tabSelected(ServerFilter.FAVOURITES),
            onClick = { onSelectedChange(ServerFilter.FAVOURITES) },
            position = SegmentPosition.MIDDLE,
        ) {
            Text(stringResource(SharedRes.strings.favourites))
        }
        // No "Subscribed" tab: following a server is what arms its wipe alert,
        // so that tab would list exactly the servers "Favourites" already does.
        // ServerFilter.SUBSCRIBED itself stays - it is still the query-cache key
        // the subscription sync writes under.
        AppSegment(
            checked = wipingSoonActive,
            onClick = onWipingSoonSelected,
            position = SegmentPosition.TRAILING,
            colors = ToggleButtonDefaults.colors(
                checkedContainerColor = MaterialTheme.colorScheme.tertiary,
                checkedContentColor = MaterialTheme.colorScheme.onTertiary,
            ),
        ) {
            Text(stringResource(SharedRes.strings.wiping_soon))
        }
    }
}

/**
 * Countdown to the monthly force wipe: the hero.
 *
 * Sits on the server list because that is the app's start destination, so it
 * is seen on every launch - the point of the whole surface. Expressive where
 * Theme.kt allows it, which is motion and state rather than softer corners:
 * the card settles into place on the slow spatial spring when the screen
 * opens, every minute's new figure rolls in on the spatial spring instead of
 * blinking to the next value, and the cycle rail is a wave whose amplitude is
 * STATE - flat for most of the month, a full moving wave inside the last day,
 * the same escalation the colours make. A reader who asked the OS for less
 * motion gets the settled card, the plain figure and a flat rail.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ForceWipeCard(
    forceWipe: ForceWipeUi,
    reminderArmed: Boolean?,
    onToggleReminder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The one deliberately loud surface in the app. Everything else here is
    // built to get out of the way; this is the thing worth looking up for, and
    // it is on the start destination, so it is what the app opens with.
    //
    // Two states rather than one. Most of the month the wipe is context: a quiet
    // card, accent on the number only. Inside the last day it becomes the
    // filled, high-contrast element on the screen, because that is the window
    // where the answer changes what you do next - whether to keep building.
    val imminent = forceWipe.isImminent
    // Tertiary is the LIVE accent (2026-09-02): the wipe amber, kept for the
    // moments that are about to happen, so the imminent card stops borrowing
    // primary from every button on the screen. Quiet state stays on surface.
    val container = if (imminent) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val onContainer = if (imminent) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    // The eyebrow and the date are secondary, but they are still text and still
    // owe 4.5:1. De-emphasised with a *role* rather than with alpha: the first
    // cut used onContainer at 70%, which composites to 4.33:1 on the imminent
    // card - under the floor. Measured 2026-09-02 for the tertiary pair:
    // onTertiaryContainer on tertiaryContainer is 6.85:1 light (#574000 on
    // #F5D488) and 7.25:1 dark (#FFDF9E on #5B4300); the quiet roles measure
    // 7.61 / 9.67 as before.
    val secondaryText = if (imminent) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val accent = if (imminent) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val motion = MaterialTheme.motionScheme
    val reduceMotion = prefersReducedMotion()

    // The state flip is felt: one confirm tick when the card escalates to
    // imminent WHILE on screen — never on arrival, which would tap the reader
    // on every visit inside the last day.
    val haptics = LocalHapticFeedback.current
    var seenImminent by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(imminent) {
        if (seenImminent != null && imminent) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        seenImminent = imminent
    }

    // The entrance: from slightly smaller and transparent to settled, once per
    // arrival on the screen. Read in the draw layer only.
    val settle = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val settleSpec = motion.slowSpatialSpec<Float>()
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) settle.snapTo(1f) else settle.animateTo(1f, settleSpec)
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = settle.value
                alpha = p
                scaleX = 0.96f + 0.04f * p
                scaleY = 0.96f + 0.04f * p
            },
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(containerColor = container),
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) {
            // One unit per slot: the figure that changed rolls up into place and the old one
            // rolls out above it, on the spatial spring, while the day and hour beside it stand
            // still - the whole string used to roll on every minute. A reader who asked for less
            // motion sees a plain swap. Tabular figures keep each slot's width fixed so the row
            // never shuffles.
            val figureStyle = MaterialTheme.typography.displaySmallEmphasized.copy(
                fontFeatureSettings = TabularFigures,
            )
            val dateStyle = MaterialTheme.typography.bodyMedium
            val countdown = forceWipe.countdown
            val segments = forceWipe.countdownSegments
            val textMeasurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val unitGap = spacing.small
            // The figure is read as one line, "18d 8h 20m". Its size is worked out for the
            // widest figure of this shape - every digit swapped for the font's widest - rather
            // than for the minute on screen, and fitted a hair under the room there is.
            // Measuring the live value let the size follow the digits, and the scaled font size
            // rounds: "16d 8h 24m" came out a pixel too wide and the flow put "24m" on a line of
            // its own while "23m" fitted, so the card changed height as the minute ticked
            // (iPhone 17 Pro, 2026-09-15). Now the size moves only when a unit gains or loses a
            // digit.
            val shape = segments.map { segment ->
                segment.map { char -> if (char.isDigit()) '0' else char }.joinToString("")
            }
            val naturalFigureWidth = remember(shape, figureStyle, density) {
                fun widthOf(text: String): Double = textMeasurer.measure(
                    text = text,
                    style = figureStyle,
                    softWrap = false,
                    maxLines = 1,
                ).size.width.toDouble()
                val widestDigit = ('0'..'9').maxBy { widthOf(it.toString()) }
                shape.sumOf { segment -> widthOf(segment.replace('0', widestDigit)) } +
                    with(density) { unitGap.toPx() } * (shape.size - 1).coerceAtLeast(0)
            }

            val eyebrow: @Composable () -> Unit = {
                Text(
                    text = stringResource(SharedRes.strings.force_wipe).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = ForceWipeEyebrowTracking,
                    color = secondaryText,
                )
            }
            val figure: @Composable () -> Unit = {
                BoxWithConstraints {
                    val fittedStyle = remember(naturalFigureWidth, figureStyle, maxWidth, density) {
                        val available =
                            (with(density) { maxWidth.toPx() } * CountdownFitSafety).toDouble()
                        val scale = if (naturalFigureWidth > available && naturalFigureWidth > 0.0) {
                            (available / naturalFigureWidth).toFloat()
                                .coerceAtLeast(MinCountdownScale)
                        } else {
                            1f
                        }
                        if (scale == 1f) {
                            figureStyle
                        } else {
                            figureStyle.copy(
                                fontSize = figureStyle.fontSize * scale,
                                lineHeight = if (figureStyle.lineHeight.isSpecified) {
                                    figureStyle.lineHeight * scale
                                } else {
                                    figureStyle.lineHeight
                                },
                            )
                        }
                    }
                    // Still a flow rather than a row: past the scale floor (an extreme font
                    // scale on a narrow window) it breaks between units, never inside one,
                    // instead of clipping at the edge.
                    FlowRow(
                        // Read as one figure, not three: "18d 10h 55m".
                        modifier = Modifier.clearAndSetSemantics {
                            contentDescription = countdown
                        },
                        horizontalArrangement = Arrangement.spacedBy(unitGap),
                        itemVerticalAlignment = Alignment.Bottom,
                    ) {
                        segments.forEachIndexed { index, segment ->
                            key(index) {
                                AnimatedContent(
                                    targetState = segment,
                                    transitionSpec = {
                                        if (reduceMotion) {
                                            fadeIn(motion.fastEffectsSpec()) togetherWith
                                                fadeOut(motion.fastEffectsSpec())
                                        } else {
                                            (slideInVertically(
                                                motion.defaultSpatialSpec<IntOffset>(),
                                            ) { it / 2 } + fadeIn(motion.fastEffectsSpec()))
                                                .togetherWith(
                                                    slideOutVertically(
                                                        motion.defaultSpatialSpec<IntOffset>(),
                                                    ) { -it / 2 } + fadeOut(motion.fastEffectsSpec()),
                                                )
                                        } using SizeTransform(clip = false)
                                    },
                                    label = "force-wipe-countdown-$index",
                                ) { figureText ->
                                    Text(
                                        text = figureText,
                                        style = fittedStyle,
                                        color = accent,
                                        softWrap = false,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            // Date and bell centred on each other, so the bell reads as the date's control
            // rather than a stray icon in the corner.
            val dateAndBell: @Composable () -> Unit = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = forceWipe.dateLabel,
                        style = dateStyle,
                        color = secondaryText,
                        textAlign = TextAlign.End,
                    )
                    // The reminder's state, where the reminder's subject is. The heart on a
                    // row is what arms a server's alert; this bell is the same idiom for the
                    // one wipe every server shares.
                    ForceWipeReminderBell(
                        armed = reminderArmed,
                        contentColor = secondaryText,
                        checkedColor = accent,
                        onToggle = onToggleReminder,
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val rowGap = spacing.xxmedium
                val bellGap = spacing.xxsmall
                // Side by side, the pair sitting on the countdown's baseline, while the figure
                // keeps most of its size there. A narrow window or a large font would shrink it
                // to a caption and then break "22m" beside the date (360 dp at font scale 1.3),
                // so there the date and the bell move under the figure instead and the figure
                // gets the full width. Judged on the widest figure like the size itself, so the
                // layout does not flip as the minutes change.
                val stacked = remember(
                    naturalFigureWidth, forceWipe.dateLabel, dateStyle, maxWidth, density,
                ) {
                    val dateWidth = textMeasurer.measure(
                        text = forceWipe.dateLabel,
                        style = dateStyle,
                        softWrap = false,
                        maxLines = 1,
                    ).size.width
                    val besideFigure = with(density) {
                        (maxWidth - rowGap - bellGap - ForceWipeBellSize).toPx()
                    } - dateWidth
                    (besideFigure * CountdownFitSafety).toDouble() <
                        naturalFigureWidth * StackBelowScale
                }
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxsmall)) {
                        eyebrow()
                        figure()
                        dateAndBell()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(rowGap),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxsmall),
                        ) {
                            eyebrow()
                            figure()
                        }
                        dateAndBell()
                    }
                }
            }
            // The rail answers what the countdown cannot: how far into this wipe
            // we already are. It encodes a real quantity rather than decorating -
            // a cycle runs 28 to 35 days, so it is measured against the actual
            // pair of wipes surrounding today, not a nominal month.
            ForceWipeCycleRail(
                progress = forceWipe.cycleProgress,
                trackColor = onContainer.copy(alpha = 0.15f),
                fillColor = accent,
                imminent = imminent,
            )
        }
    }
}

private val ForceWipeEyebrowTracking = 0.08.em

/** Smallest the countdown figure shrinks to before it is allowed to wrap between units. */
private const val MinCountdownScale = 0.5f

/** Share of the room the figure is fitted to: slack for the rounding of the scaled font size. */
private const val CountdownFitSafety = 0.98f

/**
 * Below this share of its natural size beside the date and the bell, the figure would read as a
 * caption; the pair moves under it instead.
 */
private const val StackBelowScale = 0.6f
private const val TabularFigures = "tnum"

/**
 * Bell toggle for the monthly force-wipe reminder, on the countdown card.
 *
 * Checked means a reminder would actually show: the stored preference AND
 * the OS permission, resolved by the view model. Until that is known the
 * footprint is reserved and empty, so the date beside it never shifts when
 * the bell arrives, and the icon fades in once it can be honest. Expressive's
 * toggleable shapes, like the follow heart: the container morphs on the
 * spring, so arming the reminder reads as a state the control took.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ForceWipeReminderBell(
    armed: Boolean?,
    contentColor: Color,
    checkedColor: Color,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val label = if (armed == true) {
        stringResource(SharedRes.strings.force_wipe_reminder_on)
    } else {
        stringResource(SharedRes.strings.force_wipe_remind_me)
    }
    val motion = MaterialTheme.motionScheme
    Box(modifier = modifier.size(ForceWipeBellSize), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = armed != null,
            enter = fadeIn(motion.fastEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
        ) {
            IconToggleButton(
                checked = armed == true,
                onCheckedChange = { checked ->
                    haptics.performHapticFeedback(
                        if (checked) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
                    )
                    onToggle()
                },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = contentColor,
                    checkedContentColor = checkedColor,
                ),
                modifier = Modifier.size(ForceWipeBellSize),
            ) {
                Icon(
                    imageVector = if (armed == true) {
                        Icons.Filled.NotificationsActive
                    } else {
                        Icons.Outlined.NotificationsNone
                    },
                    // Carried by the icon alone, as on the follow heart, so a
                    // screen reader says it once.
                    contentDescription = label,
                    modifier = Modifier.size(ForceWipeBellIconSize),
                )
            }
        }
    }
}

private val ForceWipeBellSize = 40.dp
private val ForceWipeBellIconSize = 20.dp

/**
 * Progress through the current wipe cycle, as Material's wavy linear
 * indicator. The wave's amplitude is the card's second state channel beside
 * colour: flat while the wipe is context, a full travelling wave inside the
 * last day, and flat again for a reader who asked the OS for less motion.
 * The rail restates the countdown visually; the countdown text above already
 * says it, so announcing it again is noise.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ForceWipeCycleRail(
    progress: Float,
    trackColor: Color,
    fillColor: Color,
    imminent: Boolean,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = prefersReducedMotion()
    val waveAmplitude by animateFloatAsState(
        targetValue = if (imminent && !reduceMotion) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "force-wipe-wave",
    )
    LinearWavyProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics {},
        color = fillColor,
        trackColor = trackColor,
        amplitude = { waveAmplitude },
    )
}

@Composable
private fun ServerScreenPreview() {
    RustHubTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            val state = remember { mutableStateOf(ServerState()) }
            ServerScreen(
                state = state,
                onAction = {},
                pagedList = flowOf(PagingData.from(emptyList<ServerListItemUi>()))
                    .collectAsLazyPagingItems()
            )
        }
    }
}
