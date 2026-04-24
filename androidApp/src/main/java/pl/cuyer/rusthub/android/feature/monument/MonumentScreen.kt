package pl.cuyer.rusthub.android.feature.monument

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.ads.rememberInlineAdStableGate
import pl.cuyer.rusthub.android.designsystem.MonumentListItem
import pl.cuyer.rusthub.android.designsystem.MonumentListItemShimmer
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.theme.spacing
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.NativeAdSlotState
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.ads.inlineAdInsertIndex
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.monument.MonumentAction
import pl.cuyer.rusthub.presentation.features.monument.MonumentState
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.util.StringProvider

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class
)
@Composable
fun MonumentScreen(
    state: State<MonumentState>,
    onAction: (MonumentAction) -> Unit,
    pagedList: LazyPagingItems<Monument>,
    uiEvent: Flow<UiEvent>,
    onNavigate: (NavKey) -> Unit,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val uiState = state.value
    val textFieldState = rememberTextFieldState("")
    val searchQueryUi = remember(uiState.searchQueries) { uiState.searchQueries.toImmutableList() }
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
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
            onAdAction(AdAction.WarmUp(AdPlacement.MONUMENT_LIST))
        }
    }

    LaunchedEffect(shouldAcquireAd) {
        if (shouldAcquireAd) {
            onAdAction(AdAction.Acquire(AdPlacement.MONUMENT_LIST))
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            MonumentScreenScrollToTopFab(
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
            MonumentScreenTopBar(
                modifier = with(scrollBehavior) { Modifier.searchBarScrollBehavior() },
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedType = uiState.selectedType,
                onSearchTriggered = {
                    onAction(MonumentAction.OnSearch(textFieldState.text.toString()))
                },
                onDeleteSearchQuery = {
                    if (it.isBlank()) onAction(MonumentAction.DeleteSearchQueries)
                    else onAction(MonumentAction.DeleteSearchQueryByQuery(it))
                },
                onClearSearchQuery = { onAction(MonumentAction.OnClearSearchQuery) },
                onTypeChange = { onAction(MonumentAction.OnTypeChange(it)) }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        MonumentScreenContent(
            innerPadding = innerPadding,
            pagedList = pagedList,
            lazyListState = lazyListState,
            pullToRefreshState = pullToRefreshState,
            syncState = uiState.syncState,
            showInlineAd = shouldRenderInlineAd,
            adInsertAfter = adState.value.adInsertAfter,
            adSlotState = adSlotState,
            onRefresh = {
                onAction(MonumentAction.OnRefresh)
                pagedList.refresh()
            },
            onError = { onAction(MonumentAction.OnError(it)) },
            onMonumentClick = { onAction(MonumentAction.OnMonumentClick(it)) },
            onAdAction = onAdAction,
        )
    }
}

@Composable
private fun MonumentScreenTopBar(
    textFieldState: TextFieldState,
    searchQueryUi: ImmutableList<SearchQueryUi>,
    selectedType: MonumentType?,
    onSearchTriggered: () -> Unit,
    onDeleteSearchQuery: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onTypeChange: (MonumentType?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        RustSearchBarTopAppBar(
            textFieldState = textFieldState,
            onSearchTriggered = onSearchTriggered,
            onOpenFilters = {},
            searchQueryUi = { searchQueryUi },
            onDelete = onDeleteSearchQuery,
            onClearSearchQuery = onClearSearchQuery,
            resourceId = SharedRes.strings.search_monuments.resourceId,
            showFiltersIcon = false,
        )
        MonumentTypeChips(
            selected = selectedType,
            onSelectedChange = onTypeChange,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
    }
}

@Composable
private fun MonumentScreenScrollToTopFab(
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
        ),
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
private fun MonumentScreenContent(
    innerPadding: PaddingValues,
    pagedList: LazyPagingItems<Monument>,
    lazyListState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    syncState: MonumentSyncState,
    showInlineAd: Boolean,
    adInsertAfter: Int,
    adSlotState: NativeAdSlotState?,
    onRefresh: () -> Unit,
    onError: (Throwable) -> Unit,
    onMonumentClick: (String) -> Unit,
    onAdAction: (AdAction) -> Unit,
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
        if (syncState == MonumentSyncState.PENDING) {
            MonumentPendingSyncContent()
        } else {
            val loadState = pagedList.loadState
            when {
                loadState.refresh is LoadState.Loading -> MonumentPendingSyncContent()
                loadState.refresh is LoadState.Error -> {
                    MonumentErrorContent()
                    onError((loadState.refresh as LoadState.Error).error)
                }

                pagedList.itemCount == 0 &&
                        loadState.refresh is LoadState.NotLoading &&
                        loadState.append.endOfPaginationReached -> {
                    MonumentEmptyContent()
                }

                else -> {
                    MonumentPagedListContent(
                        pagedList = pagedList,
                        lazyListState = lazyListState,
                        showInlineAd = showInlineAd,
                        adInsertAfter = adInsertAfter,
                        adSlotState = adSlotState,
                        onAdAction = onAdAction,
                        onMonumentClick = onMonumentClick
                    )
                }
            }
        }
    }
}

@Composable
private fun MonumentPendingSyncContent() {
    LazyColumn(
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
            count = 8,
            key = { it },
            contentType = { "shimmer" }
        ) {
            MonumentListItemShimmer(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@Composable
private fun MonumentErrorContent() {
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
                    fontSize = 96.sp,
                )
                Text(
                    text = stringResource(SharedRes.strings.error_oops.resourceId),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun MonumentEmptyContent() {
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
                    text = "( •_•)?",
                    style = MaterialTheme.typography.headlineLarge,
                    fontSize = 96.sp,
                )
                Text(
                    text = stringResource(SharedRes.strings.no_monuments_available.resourceId),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun MonumentPagedListContent(
    pagedList: LazyPagingItems<Monument>,
    lazyListState: LazyListState,
    showInlineAd: Boolean,
    adInsertAfter: Int,
    adSlotState: NativeAdSlotState?,
    onAdAction: (AdAction) -> Unit,
    onMonumentClick: (String) -> Unit
) {
    val adInsertIndex = inlineAdInsertIndex(pagedList.itemCount, adInsertAfter)
    val inlineAdIndex = adInsertIndex ?: -1
    val shouldShowInlineAd = showInlineAd && adInsertIndex != null
    val totalCount = pagedList.itemCount + if (shouldShowInlineAd) 1 else 0

    fun organicItemIndex(displayIndex: Int): Int {
        return if (shouldShowInlineAd && displayIndex > inlineAdIndex) {
            displayIndex - 1
        } else {
            displayIndex
        }
    }

    fun peekOrganicItem(displayIndex: Int): Monument? {
        val itemIndex = organicItemIndex(displayIndex)
        if (itemIndex !in 0 until pagedList.itemCount) {
            return null
        }
        return pagedList.peek(itemIndex)
    }

    LazyColumn(
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
            start = 0.dp,
            end = 0.dp
        ),
        state = lazyListState,
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(
            count = totalCount,
            key = { displayIndex ->
                if (shouldShowInlineAd && displayIndex == inlineAdIndex) {
                    "monument-inline-ad"
                } else {
                    val itemIndex = organicItemIndex(displayIndex)
                    peekOrganicItem(displayIndex)?.let { monument ->
                        monument.slug ?: "${monument.name.orEmpty()}|${monument.iconUrl.orEmpty()}"
                    } ?: "monument-placeholder-$itemIndex"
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
                NativeAdCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    ad = adSlotState?.activeAd,
                    isLoading = adSlotState?.isLoading == true || adSlotState == null,
                )
                DisposableEffect(adSlotState?.activeAdId) {
                    onDispose {
                        adSlotState?.activeAdId?.let { adId ->
                            onAdAction(
                                AdAction.Release(
                                    placement = AdPlacement.MONUMENT_LIST,
                                    adInstanceId = adId,
                                    destroy = false,
                                )
                            )
                        }
                    }
                }
                return@items
            }
            val itemIndex = organicItemIndex(displayIndex)
            if (itemIndex !in 0 until pagedList.itemCount) {
                return@items
            }
            val monument = pagedList[itemIndex] ?: return@items
            MonumentListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium),
                monument = monument,
                onClick = onMonumentClick
            )
        }
        if (pagedList.loadState.append is LoadState.Loading) {
            item(key = "append", contentType = "append") {
                Row(
                    modifier = Modifier
                        .animateItem()
                        .fillMaxWidth(),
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
private fun MonumentTypeChips(
    selected: MonumentType?,
    onSelectedChange: (MonumentType?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sp = koinInject<StringProvider>()
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelectedChange(null) },
                label = { Text(stringResource(SharedRes.strings.all.resourceId)) }
            )
        }
        items(MonumentType.entries.size) { index ->
            val type = MonumentType.entries[index]
            FilterChip(
                selected = selected == type,
                onClick = { onSelectedChange(type) },
                label = { Text(type.displayName(sp)) }
            )
        }
    }
}
