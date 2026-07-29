package pl.cuyer.rusthub.android.feature.server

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
import androidx.compose.material3.LoadingIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.FilterBottomSheet
import pl.cuyer.rusthub.android.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.android.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.designsystem.ServerListItem
import pl.cuyer.rusthub.android.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.android.designsystem.animateReveal
import pl.cuyer.rusthub.android.designsystem.animateScrollToTopWithSearchBar
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.appElevatedCardColors
import pl.cuyer.rusthub.android.theme.appElevatedCardElevation
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.ObserveAppLanguage
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.presentation.features.server.ActiveFilterUi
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
    val activeFiltersCount by remember(state) { derivedStateOf { state.value.activeFiltersCount } }
    val activeFilterChips by remember(state) { derivedStateOf { state.value.activeFilterChips } }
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
    // Create the search bar behavior modifier once per scrollBehavior to avoid recreating
    // a new Modifier on every composition which would force ServerScreenTopBar to
    // recompose unnecessarily.
    val topBarModifier = remember(scrollBehavior) {
        with(scrollBehavior) { Modifier.searchBarScrollBehavior() }
    }

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > 0
        }
            .distinctUntilChanged()
            .collect { showScrollToTopFab = it }
    }

    val itemCount by remember(pagedList) { derivedStateOf { pagedList.itemCount } }
    val refreshNotLoading by remember(pagedList) {
        derivedStateOf { pagedList.loadState.refresh is LoadState.NotLoading }
    }
    val appendLoadingState = remember(pagedList) {
        derivedStateOf { pagedList.loadState.append is LoadState.Loading }
    }
    val refreshError by remember(pagedList) {
        derivedStateOf { (pagedList.loadState.refresh as? LoadState.Error)?.error }
    }
    val contentState by remember(pagedList) {
        derivedStateOf {
            val loadState = pagedList.loadState
            resolveServerListContentState(
                itemCount = pagedList.itemCount,
                refresh = loadState.refresh,
                append = loadState.append,
            )
        }
    }
    val currentOnAction by rememberUpdatedState(onAction)
    val onRefresh = remember { { currentOnAction(ServerAction.OnRefresh) } }
    val onDismissSheet = remember { { showSheet = false } }
    val onLongServerClick = remember {
        { ipAddress: String? -> currentOnAction(ServerAction.OnLongServerClick(ipAddress)) }
    }
    val onServerClick = remember {
        { id: Long, name: String -> currentOnAction(ServerAction.OnServerClick(id, name)) }
    }
    val onContentAction = remember { { action: ServerAction -> currentOnAction(action) } }
    val peekServerItem = remember(pagedList) {
        { index: Int -> runCatching { pagedList.peek(index) }.getOrNull() }
    }
    val getServerItem = remember(pagedList) {
        { index: Int -> runCatching { pagedList[index] }.getOrNull() }
    }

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
                contentDescription = stringResource(SharedRes.strings.scroll_to_top.resourceId),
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
            contentState = contentState,
            isConnected = isConnected,
            isRefreshing = isRefreshing,
            showSheet = showSheet,
            filters = filters,
            activeFilters = activeFilterChips,
            isLoadingFilters = isLoadingFilters,
            resultCount = resultCount,
            onRefresh = onRefresh,
            onDismissSheet = onDismissSheet,
            onAction = onContentAction,
            pagedContent = {
                ServerPagedListContent(
                    itemCount = itemCount,
                    appendLoadingState = appendLoadingState,
                    peekItem = peekServerItem,
                    getItem = getServerItem,
                    lazyListState = lazyListState,
                    onServerLongClick = onLongServerClick,
                    onServerClick = onServerClick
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
            text = stringResource(SharedRes.strings.offline_cached_servers_info.resourceId),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ServerScreenContent(
    innerPadding: PaddingValues,
    pullToRefreshState: PullToRefreshState,
    contentState: ServerListContentState,
    isConnected: Boolean,
    isRefreshing: Boolean,
    showSheet: Boolean,
    filters: FilterUi?,
    activeFilters: ImmutableList<ActiveFilterUi>,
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
                ServerListContentState.Loading -> ServerLoadingContent()
                ServerListContentState.Error -> ServerErrorContent(onRetry = onRefresh)
                ServerListContentState.Empty -> ServerEmptyContent(
                    isConnected = isConnected,
                    onRetry = onRefresh,
                )
                ServerListContentState.Content -> pagedContent()
            }
        }

        if (showSheet) {
            FilterBottomSheet(
                filters = filters,
                activeFilters = activeFilters,
                isLoadingFilters = isLoadingFilters,
                resultCount = resultCount,
                onDismiss = onDismissSheet,
                onAction = onAction
            )
        }
    }
}

private enum class ServerListContentState {
    Loading,
    Error,
    Empty,
    Content
}

private fun resolveServerListContentState(
    itemCount: Int,
    refresh: LoadState,
    append: LoadState,
): ServerListContentState {
    return when (itemCount) {
        0 if refresh is LoadState.Loading -> ServerListContentState.Loading
        0 if refresh is LoadState.Error -> ServerListContentState.Error
        0 if refresh is LoadState.NotLoading &&
                append.endOfPaginationReached -> ServerListContentState.Empty
        0 -> ServerListContentState.Loading
        else -> ServerListContentState.Content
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
private fun ServerEmptyContent(isConnected: Boolean, onRetry: () -> Unit) {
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
                val message = if (!isConnected) {
                    stringResource(SharedRes.strings.no_servers_available_offline.resourceId)
                } else {
                    stringResource(SharedRes.strings.no_servers_available.resourceId)
                }
                ServerStateMessage(
                    icon = "( •_•)?",
                    message = message,
                    onRetry = onRetry,
                )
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
                    message = stringResource(SharedRes.strings.error_oops.resourceId),
                    onRetry = onRetry,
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
    onRetry: () -> Unit,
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
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh.resourceId))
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
    appendLoadingState: State<Boolean>,
    peekItem: (Int) -> ServerListItemUi?,
    getItem: (Int) -> ServerListItemUi?,
    lazyListState: LazyListState,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit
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
                isSubscribed = item.isSubscribed,
                onClick = onClickHandler,
                onLongClick = onLongClickHandler,
            )
        }
        item(key = "append", contentType = "append") {
            ServerAppendLoadingItem(appendLoadingState = appendLoadingState)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ServerAppendLoadingItem(
    appendLoadingState: State<Boolean>,
) {
    if (!appendLoadingState.value) return

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        LoadingIndicator()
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
                label = { Text(stringResource(SharedRes.strings.all.resourceId)) }
            )
        }
        item(key = "server-filter-favourites", contentType = "filter_chip") {
            FilterChip(
                selected = tabSelected(ServerFilter.FAVOURITES),
                onClick = { onSelectedChange(ServerFilter.FAVOURITES) },
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.favourites.resourceId)) }
            )
        }
        item(key = "server-filter-subscribed", contentType = "filter_chip") {
            FilterChip(
                selected = tabSelected(ServerFilter.SUBSCRIBED),
                onClick = { onSelectedChange(ServerFilter.SUBSCRIBED) },
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.subscribed.resourceId)) }
            )
        }
        item(key = "server-filter-wiping-soon", contentType = "filter_chip") {
            FilterChip(
                selected = wipingSoonActive,
                onClick = onWipingSoonSelected,
                shapes = FilterChipDefaults.shapes(),
                label = { Text(stringResource(SharedRes.strings.wiping_soon.resourceId)) }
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
                    text = stringResource(SharedRes.strings.force_wipe.resourceId).uppercase(),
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

@Preview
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
