package pl.cuyer.rusthub.android.feature.server

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.ads.rememberInlineAdStableGate
import pl.cuyer.rusthub.android.designsystem.FilterBottomSheet
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.designsystem.ServerListItem
import pl.cuyer.rusthub.android.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.ads.inlineAdInsertIndex
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.features.server.ServerState
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.ServerListItemUi
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerScreen(
    onNavigate: (NavKey) -> Unit,
    state: State<ServerState>,
    onAction: (ServerAction) -> Unit,
    pagedList: LazyPagingItems<ServerListItemUi>,
    uiEvent: Flow<UiEvent>,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit
) {
    val uiState = state.value
    var showSheet by rememberSaveable { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState()
    val searchQueryUi = remember(uiState.searchQuery) { uiState.searchQuery.toImmutableList() }
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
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

    val adSlotState = adState.value.adSlotState
    val hasInlineAdSlot by remember(adState.value.adInsertAfter, pagedList.itemCount) {
        derivedStateOf {
            inlineAdInsertIndex(pagedList.itemCount, adState.value.adInsertAfter) != null
        }
    }
    val hasNoRenderableAd = adSlotState?.hasFailed == true && adSlotState.activeAd == null
    val shouldRenderInlineAd = rememberInlineAdStableGate(
        showAds = adState.value.showAds,
        hasEnoughOrganicItems = hasInlineAdSlot,
        refreshState = pagedList.loadState.refresh,
        hasFailed = hasNoRenderableAd
    )
    val shouldWarmUpAd by remember(
        adState.value.showAds,
        hasInlineAdSlot,
        pagedList.loadState.refresh,
        hasNoRenderableAd,
    ) {
        derivedStateOf {
            adState.value.showAds &&
                hasInlineAdSlot &&
                pagedList.loadState.refresh is LoadState.NotLoading &&
                !hasNoRenderableAd
        }
    }
    val shouldAcquireAd by remember(shouldRenderInlineAd, adSlotState) {
        derivedStateOf {
            shouldRenderInlineAd &&
                adSlotState?.activeAd == null &&
                adSlotState?.isLoading != true
        }
    }

    ObserveAsEvents(uiEvent) { event ->
        when (event) {
            is UiEvent.Navigate -> onNavigate(event.destination)
            is UiEvent.OnScrollToIndex -> {
                coroutineScope.launch {
                    val targetIndex = event.index.coerceAtLeast(0)
                    lazyListState.animateScrollToItem(targetIndex)
                    scrollBehavior.scrollOffset = 1f
                }
            }

            UiEvent.NavigateUp -> Unit
        }
    }

    LaunchedEffect(shouldWarmUpAd) {
        if (shouldWarmUpAd) {
            onAdAction(AdAction.WarmUp(AdPlacement.SERVER_LIST))
        }
    }

    LaunchedEffect(shouldAcquireAd) {
        if (shouldAcquireAd) {
            onAdAction(AdAction.Acquire(AdPlacement.SERVER_LIST))
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            ServerScreenScrollToTopFab(
                visible = showScrollToTopFab,
                onClick = {
                    coroutineScope.launch {
                        lazyListState.animateScrollToItem(0)
                        scrollBehavior.scrollOffset = 1f
                    }
                }
            )
        },
        topBar = {
            ServerScreenTopBar(
                modifier = with(scrollBehavior) { Modifier.searchBarScrollBehavior() },
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                filters = uiState.filters,
                selectedFilter = uiState.filters?.filter ?: ServerFilter.ALL,
                isConnected = uiState.isConnected,
                onSearchTriggered = {
                    onAction(ServerAction.OnSearch(textFieldState.text.toString()))
                },
                onOpenFilters = { showSheet = true },
                onDelete = {
                    if (it.isBlank()) onAction(ServerAction.DeleteSearchQueries)
                    else onAction(ServerAction.DeleteSearchQueryByQuery(it))
                },
                onClearSearchQuery = { onAction(ServerAction.OnClearSearchQuery) },
                onSelectedFilterChange = { onAction(ServerAction.OnFilterChange(it)) }
            )
        },
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        ServerScreenContent(
            innerPadding = innerPadding,
            pagedList = pagedList,
            lazyListState = lazyListState,
            pullToRefreshState = pullToRefreshState,
            showInlineAd = shouldRenderInlineAd,
            adInsertAfter = adState.value.adInsertAfter,
            adSlotState = adSlotState,
            isConnected = uiState.isConnected,
            isRefreshing = uiState.isRefreshing,
            showSheet = showSheet,
            filters = uiState.filters,
            isLoadingFilters = uiState.isLoadingFilters,
            onRefresh = { onAction(ServerAction.OnRefresh) },
            onError = { onAction(ServerAction.OnError(it)) },
            onServerLongClick = { onAction(ServerAction.OnLongServerClick(it)) },
            onServerClick = { id, name -> onAction(ServerAction.OnServerClick(id, name)) },
            onDismissSheet = { showSheet = false },
            onAction = onAction,
            onAdAction = onAdAction,
        )
    }
}

@Composable
private fun ServerScreenTopBar(
    textFieldState: TextFieldState,
    searchQueryUi: ImmutableList<SearchQueryUi>,
    filters: FilterUi?,
    selectedFilter: ServerFilter,
    isConnected: Boolean,
    onSearchTriggered: () -> Unit,
    onOpenFilters: () -> Unit,
    onDelete: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onSelectedFilterChange: (ServerFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        RustSearchBarTopAppBar(
            textFieldState = textFieldState,
            onSearchTriggered = onSearchTriggered,
            onOpenFilters = onOpenFilters,
            searchQueryUi = { searchQueryUi },
            onDelete = onDelete,
            onClearSearchQuery = onClearSearchQuery,
            showFiltersIcon = true,
            filterUi = { filters },
        )
        ServerFilterChips(
            selected = selectedFilter,
            onSelectedChange = onSelectedFilterChange,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        ServerOfflineBanner(isVisible = !isConnected)
    }
}

@Composable
private fun ServerScreenScrollToTopFab(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessVeryLow
            )
        ) + scaleIn(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 150)
        )
    ) {
        FloatingActionButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Default.ArrowUpward,
                contentDescription = stringResource(SharedRes.strings.scroll_to_top.resourceId),
                tint = contentColorFor(FloatingActionButtonDefaults.containerColor)
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ServerScreenContent(
    innerPadding: PaddingValues,
    pagedList: LazyPagingItems<ServerListItemUi>,
    lazyListState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    showInlineAd: Boolean,
    adInsertAfter: Int,
    adSlotState: NativeAdSlotState?,
    isConnected: Boolean,
    isRefreshing: Boolean,
    showSheet: Boolean,
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    onRefresh: () -> Unit,
    onError: (Throwable) -> Unit,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit,
    onDismissSheet: () -> Unit,
    onAction: (ServerAction) -> Unit,
    onAdAction: (AdAction) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        val loadState = pagedList.loadState
        val itemCount = pagedList.itemCount
        val refreshError = (loadState.refresh as? LoadState.Error)?.error
        LaunchedEffect(refreshError) {
            refreshError?.let(onError)
        }
        when {
            itemCount == 0 && loadState.refresh is LoadState.Loading -> ServerLoadingContent()
            itemCount == 0 && refreshError != null -> {
                ServerErrorContent()
            }

            itemCount == 0 &&
                    loadState.refresh is LoadState.NotLoading &&
                    loadState.append.endOfPaginationReached -> {
                ServerEmptyContent(isConnected = isConnected)
            }

            else -> {
                ServerPagedListContent(
                    pagedList = pagedList,
                    lazyListState = lazyListState,
                    showInlineAd = showInlineAd,
                    adInsertAfter = adInsertAfter,
                    adSlotState = adSlotState,
                    onAdAction = onAdAction,
                    onServerLongClick = onServerLongClick,
                    onServerClick = onServerClick
                )
            }
        }

        if (showSheet) {
            FilterBottomSheet(
                filters = filters,
                isLoadingFilters = isLoadingFilters,
                onDismiss = onDismissSheet,
                onAction = onAction
            )
        }
    }
}

@Composable
private fun ServerLoadingContent() {
    LazyColumn(
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
            start = 0.dp,
            end = 0.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.medium)
    ) {
        items(
            count = 6,
            key = { it },
            contentType = { "shimmer" }
        ) {
            ServerListItemShimmer(
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@Composable
private fun ServerEmptyContent(isConnected: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val message = if (!isConnected) {
                    stringResource(SharedRes.strings.no_servers_available_offline.resourceId)
                } else {
                    stringResource(SharedRes.strings.no_servers_available.resourceId)
                }
                Text(
                    text = "( •_•)?",
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    fontSize = 96.sp
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ServerErrorContent() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "(×_×)",
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    fontSize = 96.sp
                )
                Text(
                    text = stringResource(SharedRes.strings.error_oops.resourceId),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ServerPagedListContent(
    pagedList: LazyPagingItems<ServerListItemUi>,
    lazyListState: LazyListState,
    showInlineAd: Boolean,
    adInsertAfter: Int,
    adSlotState: NativeAdSlotState?,
    onAdAction: (AdAction) -> Unit,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit
) {
    val itemCount = pagedList.itemCount
    val adInsertIndex = inlineAdInsertIndex(itemCount, adInsertAfter)
    val inlineAdIndex = adInsertIndex ?: -1
    val shouldShowInlineAd = showInlineAd && adInsertIndex != null
    val totalCount = itemCount + if (shouldShowInlineAd) 1 else 0

    fun organicItemIndex(displayIndex: Int): Int {
        return if (shouldShowInlineAd && displayIndex > inlineAdIndex) {
            displayIndex - 1
        } else {
            displayIndex
        }
    }

    fun peekOrganicItem(displayIndex: Int): ServerListItemUi? {
        val itemIndex = organicItemIndex(displayIndex)
        if (itemIndex !in 0 until pagedList.itemCount) {
            return null
        }
        return runCatching { pagedList.peek(itemIndex) }.getOrNull()
    }

    LazyColumn(
        state = lazyListState,
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
            start = 0.dp,
            end = 0.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(
            count = totalCount,
            key = { displayIndex ->
                if (shouldShowInlineAd && displayIndex == inlineAdIndex) {
                    "server-inline-ad"
                } else {
                    val itemIndex = organicItemIndex(displayIndex)
                    peekOrganicItem(displayIndex)?.id?.let { id ->
                        "server-$id"
                    } ?: "server-placeholder-$itemIndex"
                }
            },
            contentType = { displayIndex ->
                if (shouldShowInlineAd && displayIndex == inlineAdIndex) {
                    "ad"
                } else if (peekOrganicItem(displayIndex) == null) {
                    "placeholder"
                } else {
                    "item"
                }
            }
        ) { displayIndex ->
            if (shouldShowInlineAd && displayIndex == inlineAdIndex) {
                ServerInlineAdItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    adSlotState = adSlotState,
                    onAdAction = onAdAction
                )
                return@items
            }

            val itemIndex = organicItemIndex(displayIndex)
            if (itemIndex !in 0 until pagedList.itemCount) {
                return@items
            }
            val item = runCatching { pagedList[itemIndex] }.getOrNull()
            if (item == null) {
                ServerListItemShimmer(
                    modifier = Modifier.padding(horizontal = spacing.xmedium)
                )
                return@items
            }
            val interactionSource = remember { MutableInteractionSource() }
            ServerListItem(
                modifier = Modifier
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        onLongClick = { onServerLongClick(item.serverIp) },
                        onClick = {
                            onServerClick(
                                item.id ?: Long.MAX_VALUE,
                                item.name
                            )
                        },
                        onClickLabel = stringResource(SharedRes.strings.view_details.resourceId)
                    ),
                serverName = item.name,
                flag = item.flag,
                labels = item.labels,
                details = item.details,
                isOnline = item.isOnline
            )
        }
        if (pagedList.loadState.append is LoadState.Loading) {
            item(key = "append", contentType = "append") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        Modifier
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerInlineAdItem(
    adSlotState: NativeAdSlotState?,
    onAdAction: (AdAction) -> Unit,
    modifier: Modifier = Modifier
) {
    NativeAdCard(
        modifier = modifier,
        ad = adSlotState?.activeAd,
        isLoading = adSlotState?.isLoading == true || adSlotState == null,
    )
    DisposableEffect(adSlotState?.activeAdId) {
        onDispose {
            adSlotState?.activeAdId?.let { adId ->
                onAdAction(
                    AdAction.Release(
                        placement = AdPlacement.SERVER_LIST,
                        adInstanceId = adId,
                        destroy = false,
                    )
                )
            }
        }
    }
}

@Composable
private fun ServerOfflineBanner(isVisible: Boolean) {
    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(
            animationSpec = spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioLowBouncy
            )
        ),
        exit = slideOutVertically(
            animationSpec = spring(
                stiffness = Spring.StiffnessLow,
                dampingRatio = Spring.DampingRatioLowBouncy
            )
        )
    ) {
        Text(
            textAlign = TextAlign.Center,
            text = stringResource(SharedRes.strings.offline_cached_servers_info.resourceId),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.xsmall)
                .background(MaterialTheme.colorScheme.secondary)
        )
    }
}

@Composable
private fun ServerFilterChips(
    selected: ServerFilter,
    onSelectedChange: (ServerFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        item {
            FilterChip(
                selected = selected == ServerFilter.ALL,
                onClick = { onSelectedChange(ServerFilter.ALL) },
                label = { Text(stringResource(SharedRes.strings.all.resourceId)) }
            )
        }
        item {
            FilterChip(
                selected = selected == ServerFilter.FAVOURITES,
                onClick = { onSelectedChange(ServerFilter.FAVOURITES) },
                label = { Text(stringResource(SharedRes.strings.favourites.resourceId)) }
            )
        }
        item {
            FilterChip(
                selected = selected == ServerFilter.SUBSCRIBED,
                onClick = { onSelectedChange(ServerFilter.SUBSCRIBED) },
                label = { Text(stringResource(SharedRes.strings.subscribed.resourceId)) }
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
                onNavigate = {},
                uiEvent = MutableStateFlow(
                    UiEvent.Navigate(
                        ServerDetails(
                            id = 1,
                            name = "Repulsion"
                        )
                    )
                ),
                pagedList = flowOf(PagingData.from(emptyList<ServerListItemUi>()))
                    .collectAsLazyPagingItems(),
                adState = remember { mutableStateOf(NativeAdState()) },
                onAdAction = {}
            )
        }
    }
}
