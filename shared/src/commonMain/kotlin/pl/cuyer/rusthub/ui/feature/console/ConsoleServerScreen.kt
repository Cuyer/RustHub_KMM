package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.resources.compose.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.console_source_note
import pl.cuyer.rusthub.console_wipe_alert_prompt_body
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.formatLastWipe
import pl.cuyer.rusthub.domain.model.formatNextWipe
import pl.cuyer.rusthub.favourites
import pl.cuyer.rusthub.last_wipe
import pl.cuyer.rusthub.next_wipe
import pl.cuyer.rusthub.offline_cached_servers_info
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerAction
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerState
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.scroll_to_top
import pl.cuyer.rusthub.slots
import pl.cuyer.rusthub.team_limit
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.ListAppendState
import pl.cuyer.rusthub.ui.designsystem.ListContentState
import pl.cuyer.rusthub.ui.designsystem.ListEntrance
import pl.cuyer.rusthub.ui.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.designsystem.ServerListItem
import pl.cuyer.rusthub.ui.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.ServerListStates
import pl.cuyer.rusthub.ui.designsystem.SinglePaneListMaxWidth
import pl.cuyer.rusthub.ui.designsystem.WipeAlertPromptSheet
import pl.cuyer.rusthub.ui.designsystem.listChrome
import pl.cuyer.rusthub.ui.designsystem.listChromeSpacer
import pl.cuyer.rusthub.ui.designsystem.listEntranceNow
import pl.cuyer.rusthub.ui.designsystem.listRowEntrance
import pl.cuyer.rusthub.ui.designsystem.rememberDisplayedListContentState
import pl.cuyer.rusthub.ui.designsystem.rememberPagerSwapGhostRows
import pl.cuyer.rusthub.ui.designsystem.resolveListAppendState
import pl.cuyer.rusthub.ui.designsystem.resolveListContentState
import pl.cuyer.rusthub.ui.designsystem.statusBarProtection
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.PermissionsBindEffect
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.wiping_soon

/**
 * The console server list, built as PC's [pl.cuyer.rusthub.ui.feature.server.ServerScreen]
 * is: the chrome rides on the rows, the shared state block crossfades between skeleton,
 * error, empty and rows, pull-to-refresh forces a sync of the current query, and every row
 * is a [ServerListItem].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsoleServerScreen(
    state: State<ConsoleServerState>,
    onAction: (ConsoleServerAction) -> Unit,
    pagedList: LazyPagingItems<ConsoleServer>,
    listRefresh: Flow<Unit>,
    platformSwitch: @Composable () -> Unit,
) {
    val query by remember(state) { derivedStateOf { state.value.query } }
    val activeFiltersCount by remember(state) { derivedStateOf { state.value.activeFiltersCount } }
    val isFilterSheetOpen by remember(state) { derivedStateOf { state.value.isFilterSheetOpen } }
    val followOverrides by remember(state) { derivedStateOf { state.value.followOverrides } }
    val wipeAlertPrompt by remember(state) { derivedStateOf { state.value.wipeAlertPrompt } }
    val wipingSoonAvailable by remember(state) { derivedStateOf { state.value.wipingSoonAvailable } }
    val recommendedAvailable by remember(state) { derivedStateOf { state.value.recommendedAvailable } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val searchQueries by remember(state) { derivedStateOf { state.value.searchQueries } }
    val resultCount by remember(state) { derivedStateOf { state.value.resultCount } }
    val scrollToIndex by remember(state) { derivedStateOf { state.value.scrollToIndex } }
    val textFieldState = rememberTextFieldState(query.name.orEmpty())
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    // Shared by the list and the chrome over it, as on PC, so a drag that starts on the
    // bar bounces the rows on iOS exactly as one that starts on a row.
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
    // A tab, filter or search change rebuilds the Pager. Keyed on the query the Pager is
    // built from, the grace period keeps the outgoing rows up instead of crossfading to
    // the skeleton and back on every change.
    val displayedContentState = rememberDisplayedListContentState(contentState, generation = query)
    // The rows rise in once. Saveable, so a return from details, which recomposes the
    // list with its rows already there, does not stage the arrival again.
    var pendingEntrance by rememberSaveable { mutableStateOf(true) }
    // The chrome rides on the rows while there are rows; over a skeleton, an error or an
    // empty state it stays put.
    val chromeModifier = Modifier.listChrome(
        listState = lazyListState.takeIf { displayedContentState == ListContentState.Content },
        overscrollEffect = overscrollEffect,
    )
    val currentOnAction by rememberUpdatedState(onAction)
    val onRefresh = remember { { currentOnAction(ConsoleServerAction.OnRefresh) } }
    val onBrowseAll = remember {
        { currentOnAction(ConsoleServerAction.OnTabChange(ConsoleListTab.ALL)) }
    }
    val onServerClick = remember {
        { server: ConsoleServer -> currentOnAction(ConsoleServerAction.OnServerClick(server)) }
    }
    val onToggleFollow = remember {
        { server: ConsoleServer -> currentOnAction(ConsoleServerAction.OnToggleFollow(server)) }
    }

    // A follow change in Favourites asks for a reload, so the sync that follows it
    // refetches the stale Favourites key instead of only re-reading the cache.
    val currentPagedList by rememberUpdatedState(pagedList)
    LaunchedEffect(listRefresh) {
        listRefresh.collect { currentPagedList.refresh() }
    }

    // The console list is where most console follows start, and it can be the only
    // screen composed after a configuration change: moko needs the controller bound to the
    // Activity before the follow asks about notifications, as on the PC list.
    val permissionsController = koinInject<PermissionsController>()
    PermissionsBindEffect(permissionsController)

    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(ConsoleServerAction.OnError(it)) }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            // Item 0 is the chrome spacer, so the top of the list is also the bar fully
            // back in place.
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            currentOnAction(ConsoleServerAction.OnScrollConsumed)
        }
    }

    Scaffold(
        modifier = Modifier.statusBarProtection(),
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
            Column(modifier = chromeModifier) {
                RustSearchBarTopAppBar(
                    textFieldState = textFieldState,
                    onSearchTriggered = {
                        onAction(ConsoleServerAction.OnSearch(textFieldState.text.toString()))
                    },
                    onOpenFilters = { onAction(ConsoleServerAction.OnOpenFilters) },
                    searchQueryUi = searchQueries,
                    onDelete = {
                        if (it.isBlank()) {
                            onAction(ConsoleServerAction.DeleteSearchQueries)
                        } else {
                            onAction(ConsoleServerAction.DeleteSearchQueryByQuery(it))
                        }
                    },
                    onClearSearchQuery = { onAction(ConsoleServerAction.OnClearSearch) },
                    showFiltersIcon = true,
                    activeFiltersCount = activeFiltersCount,
                )
                platformSwitch()
                ConsoleTabsRow(
                    selected = query.tab,
                    wipingSoonAvailable = wipingSoonAvailable,
                    onSelect = { onAction(ConsoleServerAction.OnTabChange(it)) },
                    modifier = Modifier.padding(horizontal = spacing.xmedium),
                )
                OfflineCachedBanner(
                    visible = !isConnected,
                    text = stringResource(SharedRes.strings.offline_cached_servers_info),
                )
            }
        },
    ) { innerPadding ->
        // The chrome sits in the top-bar slot at its full height and slides over the
        // list, so the list opens with a spacer this tall instead of padding.
        val chromeHeight = innerPadding.calculateTopPadding()
        ServerListStates(
            contentState = displayedContentState,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pullToRefreshState = pullToRefreshState,
            chromeHeight = chromeHeight,
            listTestTag = TestTags.CONSOLE_SERVER_LIST,
            empty = {
                // Captured once, as on PC: the crossfade keeps the outgoing empty state
                // composed, and read live it would relabel itself with the incoming tab's
                // copy while fading out.
                val kind = remember { consoleListEmpty(query.tab, isConnected) }
                ConsoleListEmptyMessage(
                    kind = kind,
                    onRefresh = onRefresh,
                    onBrowseAll = onBrowseAll,
                )
            },
            modifier = Modifier
                .padding(bottom = innerPadding.calculateBottomPadding())
                .consumeWindowInsets(innerPadding)
                .fillMaxSize(),
        ) {
            // Keyless on purpose: the arrival is staged from this composition's first
            // frame, and the flag flipping below must not stage it again.
            val entrance = remember { listEntranceNow(enabled = pendingEntrance) }
            LaunchedEffect(Unit) { pendingEntrance = false }
            // While a Pager rebuild has emptied the live list, the previous rows keep
            // rendering through these accessors so the list never blanks between queries.
            val ghostRows = rememberPagerSwapGhostRows(pagedList)
            val peekItem = remember(pagedList, ghostRows) {
                { index: Int ->
                    ghostRows?.getOrNull(index)
                        ?: runCatching { pagedList.peek(index) }.getOrNull()
                }
            }
            val getItem = remember(pagedList, ghostRows) {
                { index: Int ->
                    ghostRows?.getOrNull(index)
                        ?: runCatching { pagedList[index] }.getOrNull()
                }
            }
            ConsolePagedListContent(
                itemCount = ghostRows?.size ?: pagedList.itemCount,
                appendState = appendState,
                onRetryAppend = onRetryAppend,
                peekItem = peekItem,
                getItem = getItem,
                followOverrides = followOverrides,
                lazyListState = lazyListState,
                overscrollEffect = overscrollEffect,
                chromeHeight = chromeHeight,
                entrance = entrance,
                onServerClick = onServerClick,
                onToggleFollow = onToggleFollow,
            )
        }
    }

    if (isFilterSheetOpen) {
        ConsoleFilterSheet(
            query = query,
            recommendedAvailable = recommendedAvailable,
            resultCount = resultCount,
            onChange = { onAction(ConsoleServerAction.OnFilterChange(it)) },
            onDismiss = { onAction(ConsoleServerAction.OnDismissFilters) },
        )
    }
    wipeAlertPrompt?.let { prompt ->
        WipeAlertPromptSheet(
            serverName = prompt.serverName,
            onAllow = { onAction(ConsoleServerAction.OnAcceptWipeAlertPrompt) },
            onNotNow = { onAction(ConsoleServerAction.OnDismissWipeAlertPrompt) },
            body = SharedRes.strings.console_wipe_alert_prompt_body,
        )
    }
}

/**
 * All | Favourites | Wiping soon, as on the PC list. "Wiping soon" joins only once the
 * backend has enough wipe history to forecast from, so the row grows by itself; it lights
 * in tertiary, the live accent, like PC's.
 */
@Composable
private fun ConsoleTabsRow(
    selected: ConsoleListTab,
    wipingSoonAvailable: Boolean,
    onSelect: (ConsoleListTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val showWipingSoon = wipingSoonAvailable || selected == ConsoleListTab.WIPING_SOON
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
        AppSegment(
            checked = selected == ConsoleListTab.ALL,
            onClick = { onSelect(ConsoleListTab.ALL) },
            position = SegmentPosition.LEADING,
        ) {
            Text(stringResource(SharedRes.strings.all))
        }
        AppSegment(
            checked = selected == ConsoleListTab.FAVOURITES,
            onClick = { onSelect(ConsoleListTab.FAVOURITES) },
            position = if (showWipingSoon) SegmentPosition.MIDDLE else SegmentPosition.TRAILING,
        ) {
            Text(stringResource(SharedRes.strings.favourites))
        }
        if (showWipingSoon) {
            AppSegment(
                checked = selected == ConsoleListTab.WIPING_SOON,
                onClick = { onSelect(ConsoleListTab.WIPING_SOON) },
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
}

@Composable
private fun ConsolePagedListContent(
    itemCount: Int,
    appendState: State<ListAppendState>,
    onRetryAppend: () -> Unit,
    peekItem: (Int) -> ConsoleServer?,
    getItem: (Int) -> ConsoleServer?,
    followOverrides: Map<String, Boolean>,
    lazyListState: LazyListState,
    overscrollEffect: OverscrollEffect?,
    chromeHeight: Dp,
    entrance: ListEntrance?,
    onServerClick: (ConsoleServer) -> Unit,
    onToggleFollow: (ConsoleServer) -> Unit,
) {
    val stringProvider = koinInject<StringProvider>()
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.CONSOLE_SERVER_LIST),
        contentPadding = PaddingValues(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally,
        overscrollEffect = overscrollEffect,
    ) {
        listChromeSpacer(chromeHeight)
        items(
            count = itemCount,
            key = { index ->
                val server = if (index in 0 until itemCount) peekItem(index) else null
                server?.let { "console-${it.hashId}" } ?: "console-placeholder-$index"
            },
            contentType = { index ->
                if (index in 0 until itemCount && peekItem(index) != null) "item" else "placeholder"
            },
        ) { index ->
            val server = getItem(index)
            if (server == null) {
                ServerListItemShimmer(
                    modifier = Modifier
                        .widthIn(max = SinglePaneListMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                )
                return@items
            }
            val onClick = remember(server, onServerClick) { { onServerClick(server) } }
            val onToggle = remember(server, onToggleFollow) { { onToggleFollow(server) } }
            ConsoleServerRow(
                server = server,
                isFollowing = followOverrides[server.hashId] ?: server.isFavorite,
                stringProvider = stringProvider,
                onClick = onClick,
                onToggleFollow = onToggle,
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .animateItem()
                    .listRowEntrance(entrance, index)
                    .padding(horizontal = spacing.xmedium),
            )
        }
        item(key = "append", contentType = "append") {
            ListAppendFooter(
                appendState = appendState,
                onRetry = onRetryAppend,
                modifier = Modifier.widthIn(max = SinglePaneListMaxWidth),
            )
        }
        item(key = "source", contentType = "source") {
            Text(
                text = stringResource(SharedRes.strings.console_source_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .padding(spacing.medium),
            )
        }
    }
}

@Composable
private fun ConsoleServerRow(
    server: ConsoleServer,
    isFollowing: Boolean,
    stringProvider: StringProvider,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ServerListItem(
        modifier = modifier,
        serverName = server.name,
        // The listing carries no live status, so the region takes the status's slot;
        // a server that declares none shows its platform there instead.
        overline = server.region?.label() ?: server.platform.label(),
        isOnline = true,
        flag = null,
        labels = server.chips(),
        details = consoleRowDetails(server, stringProvider),
        isFavourite = isFollowing,
        onClick = onClick,
        // The view model ignores a second tap while a follow is in flight.
        onToggleFollow = onToggleFollow,
    )
}

@Composable
private fun consoleRowDetails(
    server: ConsoleServer,
    stringProvider: StringProvider,
): ImmutableList<DetailUi> {
    val slots = stringResource(SharedRes.strings.slots)
    val teamLimit = stringResource(SharedRes.strings.team_limit)
    val lastWipe = stringResource(SharedRes.strings.last_wipe)
    val nextWipe = stringResource(SharedRes.strings.next_wipe)
    val teamLimitValue = server.teamLimit?.let { teamLimitLabel(it) }
    return buildList {
        server.maxPlayers?.let { add(DetailUi(title = slots, value = it.toString())) }
        teamLimitValue?.let { add(DetailUi(title = teamLimit, value = it)) }
        server.lastWipeAt?.let {
            add(DetailUi(title = lastWipe, value = formatLastWipe(it, stringProvider)))
        }
        server.nextWipeAt?.let {
            add(DetailUi(title = nextWipe, value = formatNextWipe(it, stringProvider)))
        }
    }.toImmutableList()
}
