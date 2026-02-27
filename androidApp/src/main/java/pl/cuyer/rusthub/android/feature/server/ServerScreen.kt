package pl.cuyer.rusthub.android.feature.server

import android.app.Activity
import androidx.activity.compose.LocalActivity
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.BuildConfig
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.designsystem.FilterBottomSheet
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.designsystem.ServerListItem
import pl.cuyer.rusthub.android.designsystem.ServerListItemShimmer
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.stringResource
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.ads.NativeAdWrapper
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import pl.cuyer.rusthub.presentation.features.server.ServerState
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import pl.cuyer.rusthub.presentation.model.createDetails
import pl.cuyer.rusthub.presentation.model.createLabels
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.StringProvider

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun ServerScreen(
    onNavigate: (NavKey) -> Unit,
    state: State<ServerState>,
    onAction: (ServerAction) -> Unit,
    pagedList: LazyPagingItems<ServerInfoUi>,
    uiEvent: Flow<UiEvent>,
    showAds: Boolean,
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
    var isAdConsentGranted by remember { mutableStateOf(false) }
    val isAtTop by remember {
        derivedStateOf {
            lazyListState.firstVisibleItemIndex == 0 && lazyListState.firstVisibleItemScrollOffset == 0
        }
    }

    val shouldLoadAd by remember {
        derivedStateOf {
            showAds &&
                    isAdConsentGranted &&
                    !adState.value.ads.containsKey(BuildConfig.SERVERS_ADMOB_NATIVE_AD_ID) &&
                    pagedList.loadState.refresh is LoadState.NotLoading &&
                    pagedList.itemCount > 0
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

    val activity = LocalActivity.current as Activity

    LifecycleEventEffect(
        event = Lifecycle.Event.ON_START
    ) {
        onAction(ServerAction.GatherConsent(activity) {
            isAdConsentGranted = true
        }
        )
    }
    LaunchedEffect(shouldLoadAd, adState.value.ads) {
        if (shouldLoadAd && !adState.value.ads.containsKey(BuildConfig.SERVERS_ADMOB_NATIVE_AD_ID)) {
            onAdAction(AdAction.LoadAd(BuildConfig.SERVERS_ADMOB_NATIVE_AD_ID))
        }
    }


    val stringProvider = koinInject<StringProvider>()

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            ServerScreenScrollToTopFab(
                visible = !isAtTop,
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
            showAds = showAds,
            ad = { adState.value.ads.toImmutableMap() },
            isConnected = uiState.isConnected,
            showSheet = showSheet,
            filters = uiState.filters,
            isLoadingFilters = uiState.isLoadingFilters,
            stringProvider = stringProvider,
            onRefresh = {
                pagedList.refresh()
                onAction(ServerAction.RefreshOptions)
            },
            onError = { onAction(ServerAction.OnError(it)) },
            onServerLongClick = { onAction(ServerAction.OnLongServerClick(it)) },
            onServerClick = { id, name -> onAction(ServerAction.OnServerClick(id, name)) },
            onDismissSheet = { showSheet = false },
            onAction = onAction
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
                contentDescription = stringResource(SharedRes.strings.scroll_to_top),
                tint = contentColorFor(FloatingActionButtonDefaults.containerColor)
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ServerScreenContent(
    innerPadding: PaddingValues,
    pagedList: LazyPagingItems<ServerInfoUi>,
    lazyListState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    showAds: Boolean,
    ad: () -> ImmutableMap<String, NativeAdWrapper?>?,
    isConnected: Boolean,
    showSheet: Boolean,
    filters: FilterUi?,
    isLoadingFilters: Boolean,
    stringProvider: StringProvider,
    onRefresh: () -> Unit,
    onError: (Throwable) -> Unit,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit,
    onDismissSheet: () -> Unit,
    onAction: (ServerAction) -> Unit
) {
    PullToRefreshBox(
        isRefreshing = false,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
    ) {
        val loadState = pagedList.loadState
        val refreshError = (loadState.refresh as? LoadState.Error)?.error
        when {
            loadState.refresh is LoadState.Loading -> ServerLoadingContent()
            refreshError != null -> {
                ServerErrorContent()
                LaunchedEffect(refreshError) {
                    onError(refreshError)
                }
            }

            pagedList.itemCount == 0 &&
                    loadState.refresh is LoadState.NotLoading &&
                    loadState.append.endOfPaginationReached -> {
                ServerEmptyContent(isConnected = isConnected)
            }

            else -> {
                ServerPagedListContent(
                    pagedList = pagedList,
                    lazyListState = lazyListState,
                    showAds = showAds,
                    ad = ad,
                    stringProvider = stringProvider,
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
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        item(key = "empty", contentType = "empty") {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val message = if (!isConnected) {
                        stringResource(SharedRes.strings.no_servers_available_offline)
                    } else {
                        stringResource(SharedRes.strings.no_servers_available)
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
}

@Composable
private fun ServerErrorContent() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        item(key = "error", contentType = "error") {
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
                        text = stringResource(SharedRes.strings.error_oops),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerPagedListContent(
    pagedList: LazyPagingItems<ServerInfoUi>,
    lazyListState: LazyListState,
    showAds: Boolean,
    ad: () -> ImmutableMap<String, NativeAdWrapper?>?,
    stringProvider: StringProvider,
    onServerLongClick: (String?) -> Unit,
    onServerClick: (Long, String) -> Unit
) {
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
        if (showAds && pagedList.itemCount > 0 && pagedList.loadState.refresh is LoadState.NotLoading) {
            item(
                key = "ad",
                contentType = "ad"
            ) {
                NativeAdCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    ad = ad()?.get(BuildConfig.SERVERS_ADMOB_NATIVE_AD_ID)
                )
            }
        }

        items(
            count = pagedList.itemCount,
            key = { index ->
                pagedList.peek(index)?.id?.let { id ->
                    "server-$id"
                } ?: "server-placeholder-$index"
            },
            contentType = { index ->
                if (pagedList.peek(index) == null) {
                    "placeholder"
                } else {
                    "item"
                }
            }
        ) { index ->
            val item = pagedList[index]
            if (item == null) {
                ServerListItemShimmer(
                    modifier = Modifier.padding(horizontal = spacing.xmedium)
                )
                return@items
            }
            val labels = remember(item) {
                item.createLabels(stringProvider).toImmutableList()
            }
            val details = remember(item) {
                item.createDetails(stringProvider).toImmutableMap()
            }
            val interactionSource = remember { MutableInteractionSource() }
            ServerListItem(
                modifier = Modifier
                    .padding(horizontal = spacing.xmedium)
                    .combinedClickable(
                        interactionSource = interactionSource,
                        onLongClick = { onServerLongClick(item.serverIp) },
                        onClick = {
                            onServerClick(
                                item.id ?: Long.MAX_VALUE,
                                item.name ?: ""
                            )
                        },
                        onClickLabel = stringResource(SharedRes.strings.view_details)
                    ),
                serverName = item.name.orEmpty(),
                flag = item.serverFlag,
                labels = { labels },
                details = { details },
                isOnline = item.serverStatus == ServerStatus.ONLINE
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
            text = stringResource(SharedRes.strings.offline_cached_servers_info),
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
                label = { Text(stringResource(SharedRes.strings.all)) }
            )
        }
        item {
            FilterChip(
                selected = selected == ServerFilter.FAVOURITES,
                onClick = { onSelectedChange(ServerFilter.FAVOURITES) },
                label = { Text(stringResource(SharedRes.strings.favourites)) }
            )
        }
        item {
            FilterChip(
                selected = selected == ServerFilter.SUBSCRIBED,
                onClick = { onSelectedChange(ServerFilter.SUBSCRIBED) },
                label = { Text(stringResource(SharedRes.strings.subscribed)) }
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
                pagedList = flowOf(PagingData.from(emptyList<ServerInfoUi>())).collectAsLazyPagingItems(),
                showAds = true,
                adState = remember { mutableStateOf(NativeAdState()) },
                onAdAction = {}
            )
        }
    }
}
