package pl.cuyer.rusthub.ui.feature.server

import pl.cuyer.rusthub.ui.util.ReportFirstDrawWhen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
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
import pl.cuyer.rusthub.ui.designsystem.animateReveal
import pl.cuyer.rusthub.ui.designsystem.animateScrollToTopWithSearchBar
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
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
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerScreen(
    state: State<ServerState>,
    onAction: (ServerAction) -> Unit,
    pagedList: LazyPagingItems<ServerListItemUi>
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
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState()
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val searchBarRevealSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    var showScrollToTopFab by remember { mutableStateOf(false) }
    // Stored on the behavior since m3 1.5.0-alpha26, so the same instance is
    // handed to ServerScreenTopBar on every composition and it can keep skipping.
    val topBarModifier = with(scrollBehavior) { Modifier.searchBarScrollBehavior() }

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
    val listGeneration = state.value.let {
        Triple(it.selectedFilter, it.wipingSoonActive, it.query)
    }
    val displayedContentState = rememberDisplayedListContentState(contentState, listGeneration)
    // TTFD: the server list is the start destination, so "first rows (or a terminal
    // empty/error state) are on screen" is when the app is actually usable. Combined with
    // MainActivity's startup condition, this is what reportFullyDrawn waits for — and what
    // StartupTimingMetric reports as timeToFullDisplay.
    ReportFirstDrawWhen { displayedContentState != ListContentState.Loading }
    val currentOnAction by rememberUpdatedState(onAction)
    val onRefresh = remember { { currentOnAction(ServerAction.OnRefresh) } }
    val onDismissSheet = remember { { showSheet = false } }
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
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            scrollBehavior.animateReveal(searchBarRevealSpec)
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
                    coroutineScope.launch {
                        lazyListState.animateScrollToTopWithSearchBar(
                            scrollBehavior = scrollBehavior,
                            revealAnimationSpec = searchBarRevealSpec,
                        )
                    }
                },
                contentDescription = stringResource(SharedRes.strings.scroll_to_top),
            )
        },
        topBar = {
            ServerScreenTopBar(
                modifier = topBarModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueries,
                selectedFilter = selectedFilter,
                wipingSoonActive = wipingSoonActive,
                activeFiltersCount = activeFiltersCount,
                isConnected = isConnected,
                forceWipe = forceWipe,
                onSearchTriggered = {
                    onAction(ServerAction.OnSearch(textFieldState.text.toString()))
                },
                onOpenFilters = { showSheet = true },
                onDelete = {
                    if (it.isBlank()) onAction(ServerAction.DeleteSearchQueries)
                    else onAction(ServerAction.DeleteSearchQueryByQuery(it))
                },
                onClearSearchQuery = { onAction(ServerAction.OnClearSearchQuery) },
                onSelectedFilterChange = { onAction(ServerAction.OnFilterChange(it)) },
                onWipingSoonSelected = { onAction(ServerAction.OnWipingSoonSelected) }
            )
        },
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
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
            pagedContent = {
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
    onSearchTriggered: () -> Unit,
    onOpenFilters: () -> Unit,
    onDelete: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onSelectedFilterChange: (ServerFilter) -> Unit,
    onWipingSoonSelected: () -> Unit,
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
        forceWipe?.let {
            ForceWipeCard(
                forceWipe = it,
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
    pagedContent: @Composable () -> Unit,
) {
    AppPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST)
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ServerContentTransition"
        ) { state ->
            when (state) {
                ListContentState.Loading -> ServerLoadingContent()
                ListContentState.Error -> ServerErrorContent(onRetry = onRefresh)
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
                        isConnected = emptyWasConnected,
                        isFollowingFilter = emptyWasFollowingFilter,
                        onRetry = onRefresh,
                        onBrowseAll = { onAction(ServerAction.OnFilterChange(ServerFilter.ALL)) },
                    )
                }
                ListContentState.Content -> pagedContent()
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
private fun ServerLoadingContent() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        contentPadding = PaddingValues(
            top = spacing.none,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
            start = spacing.none,
            end = spacing.none
        ),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
    isConnected: Boolean,
    isFollowingFilter: Boolean,
    onRetry: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "empty", contentType = "empty") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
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
private fun ServerErrorContent(onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "error", contentType = "error") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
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
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
            textAlign = TextAlign.Center
        )
        AppFilledButton(onClick = onAction) {
            Text(actionLabel)
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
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
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit,
    onToggleFollow: (Long, String, Boolean) -> Unit
) {
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.SERVER_LIST),
        // 2. Defer inset reading to the layout phase to prevent list recomposition
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.SERVER_LIST_ITEM),
                serverName = item.name,
                flag = item.flag,
                labels = item.labels,
                details = item.details,
                isOnline = item.isOnline,
                isFavourite = item.isFavourite,
                onClick = onClickHandler,
                onToggleFollow = onToggleFollowHandler,
                onLongClick = onLongClickHandler,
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
    // it is on none of the tabs are, and picking a tab turns it off.
    fun tabSelected(filter: ServerFilter) = !wipingSoonActive && selected == filter

    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        item(key = "server-filter-all", contentType = "filter_chip") {
            FilterChip(
                selected = tabSelected(ServerFilter.ALL),
                onClick = { onSelectedChange(ServerFilter.ALL) },
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.all)) }
            )
        }
        item(key = "server-filter-favourites", contentType = "filter_chip") {
            FilterChip(
                selected = tabSelected(ServerFilter.FAVOURITES),
                onClick = { onSelectedChange(ServerFilter.FAVOURITES) },
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.favourites)) }
            )
        }
        // No "Subscribed" tab: following a server is what arms its wipe alert,
        // so that tab would list exactly the servers "Favourites" already does.
        // ServerFilter.SUBSCRIBED itself stays - it is still the query-cache key
        // the subscription sync writes under.
        item(key = "server-filter-wiping-soon", contentType = "filter_chip") {
            FilterChip(
                selected = wipingSoonActive,
                onClick = onWipingSoonSelected,
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.wiping_soon)) }
            )
        }
    }
}

/**
 * Countdown to the monthly force wipe.
 *
 * Sits on the server list because that is the app's start destination, so it
 * is seen on every launch - the point of the whole surface.
 */
@Composable
private fun ForceWipeCard(
    forceWipe: ForceWipeUi,
    modifier: Modifier = Modifier,
) {
    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        elevation = appElevatedCardElevation(),
        colors = appElevatedCardColors(),
        shape = MaterialTheme.shapes.extraSmall,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.xmedium),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(SharedRes.strings.force_wipe).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = forceWipe.countdown,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = forceWipe.dateLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
