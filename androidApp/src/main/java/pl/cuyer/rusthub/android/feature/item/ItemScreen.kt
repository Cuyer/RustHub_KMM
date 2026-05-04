package pl.cuyer.rusthub.android.feature.item

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.rememberUpdatedState
import com.skydoves.compose.stability.runtime.TraceRecomposition
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.designsystem.ItemListItem
import pl.cuyer.rusthub.android.designsystem.ItemListItemShimmer
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.rememberCurrentLanguage
import androidx.compose.ui.res.stringResource
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import androidx.compose.runtime.rememberUpdatedState
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.InlineFeedAdUiState
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.item.ItemAction
import pl.cuyer.rusthub.presentation.features.item.ItemState
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun ItemScreen(
    onNavigate: (NavKey) -> Unit,
    state: State<ItemState>,
    onAction: (ItemAction) -> Unit,
    pagedList: LazyPagingItems<ItemSummary>,
    uiEvent: Flow<UiEvent>,
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit
) {
    val searchQueryUi by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedCategory by remember(state) { derivedStateOf { state.value.selectedCategory } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val textFieldState = rememberTextFieldState()
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    val currentLanguage by rememberCurrentLanguage()
    var observedLanguage by remember { mutableStateOf(currentLanguage) }
    var showScrollToTopFab by remember { mutableStateOf(false) }
    // Create the search bar behavior modifier once per scrollBehavior to avoid recreating
    // a new Modifier on every composition which would force ItemScreenTopBar to recompose.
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

    LaunchedEffect(currentLanguage) {
        if (observedLanguage != currentLanguage) {
            observedLanguage = currentLanguage
            onAction(ItemAction.OnLanguageChange(currentLanguage))
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        onAction(ItemAction.OnLanguageChange(getCurrentAppLanguage()))
    }

    // Keep inline ad state as a State wrapper to avoid dereferencing the whole object here.
    val inlineAdStateState = remember(adState) { derivedStateOf { adState.value.inlineFeedAd } }
    val itemCount = pagedList.itemCount
    val refreshNotLoading = pagedList.loadState.refresh is LoadState.NotLoading

    LaunchedEffect(itemCount, refreshNotLoading) {
        onAdAction(
            AdAction.OnInlineFeedSnapshot(
                placement = AdPlacement.ITEM_LIST,
                organicItemCount = itemCount,
                refreshNotLoading = refreshNotLoading,
            )
        )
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

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            ItemScreenScrollToTopFab(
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
            ItemScreenTopBar(
                modifier = topBarModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedCategory = selectedCategory,
                isConnected = isConnected,
                onSearchTriggered = {
                    onAction(ItemAction.OnSearch(textFieldState.text.toString()))
                },
                onDeleteSearchQuery = {
                    if (it.isBlank()) onAction(ItemAction.DeleteSearchQueries)
                    else onAction(ItemAction.DeleteSearchQueryByQuery(it))
                },
                onClearSearchQuery = { onAction(ItemAction.OnClearSearchQuery) },
                onCategoryChange = { onAction(ItemAction.OnCategoryChange(it)) }
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
            ItemScreenContent(
            innerPadding = innerPadding,
            pagedList = pagedList,
            lazyListState = lazyListState,
            pullToRefreshState = pullToRefreshState,
                inlineAdState = inlineAdStateState,
            isConnected = isConnected,
            onRefresh = { onAction(ItemAction.OnRefresh) },
            onError = { onAction(ItemAction.OnError(it)) },
            onItemClick = { id, name -> onAction(ItemAction.OnItemClick(id, name)) },
            onAdAction = onAdAction,
        )
    }
}

@Composable
private fun ItemScreenTopBar(
    textFieldState: TextFieldState,
    searchQueryUi: ImmutableList<SearchQueryUi>,
    selectedCategory: ItemCategory?,
    isConnected: Boolean,
    onSearchTriggered: () -> Unit,
    onDeleteSearchQuery: (String) -> Unit,
    onClearSearchQuery: () -> Unit,
    onCategoryChange: (ItemCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        RustSearchBarTopAppBar(
            textFieldState = textFieldState,
            onSearchTriggered = onSearchTriggered,
            onOpenFilters = {},
            searchQueryUi = searchQueryUi,
            onDelete = onDeleteSearchQuery,
            onClearSearchQuery = onClearSearchQuery,
            showFiltersIcon = false,
            resourceId = SharedRes.strings.search_items.resourceId
        )
        ItemCategoryChips(
            selected = selectedCategory,
            onSelectedChange = onCategoryChange,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        ItemOfflineBanner(isVisible = !isConnected)
    }
}

@Composable
private fun ItemScreenScrollToTopFab(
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
private fun ItemScreenContent(
    innerPadding: PaddingValues,
    pagedList: LazyPagingItems<ItemSummary>,
    lazyListState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    inlineAdState: State<InlineFeedAdUiState>,
    isConnected: Boolean,
    onRefresh: () -> Unit,
    onError: (Throwable) -> Unit,
    onItemClick: (Long, String) -> Unit,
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
            // Tag the wrapper, not the inner LazyColumn — see ServerScreen
            // for the rationale (Loading / Error / Empty / Content all
            // need the same anchor for journey waits).
            .testTag(TestTags.ITEM_LIST),
    ) {
        val loadState = pagedList.loadState
        val itemCount = pagedList.itemCount
        val refreshError = (loadState.refresh as? LoadState.Error)?.error
        LaunchedEffect(refreshError) {
            refreshError?.let(onError)
        }
        val contentState = resolveItemListContentState(
            itemCount = itemCount,
            refresh = loadState.refresh,
            append = loadState.append,
        )
        AnimatedContent(
            targetState = contentState,
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) togetherWith
                    fadeOut(animationSpec = tween(300))
            },
            label = "ItemContentTransition"
        ) { state ->
            when (state) {
                ItemListContentState.Loading -> ItemLoadingContent()
                ItemListContentState.Error -> ItemErrorContent()
                ItemListContentState.Empty -> ItemEmptyContent(isConnected = isConnected)
                ItemListContentState.Content -> {
                    ItemPagedListContent(
                        pagedList = pagedList,
                        lazyListState = lazyListState,
                        inlineAdState = inlineAdState,
                        onAdAction = onAdAction,
                        onItemClick = onItemClick
                    )
                }
            }
        }
    }
}

private enum class ItemListContentState {
    Loading,
    Error,
    Empty,
    Content
}

private fun resolveItemListContentState(
    itemCount: Int,
    refresh: LoadState,
    append: LoadState,
): ItemListContentState {
    return when {
        itemCount == 0 && refresh is LoadState.Loading -> ItemListContentState.Loading
        itemCount == 0 && refresh is LoadState.Error -> ItemListContentState.Error
        itemCount == 0 &&
            refresh is LoadState.NotLoading &&
            append.endOfPaginationReached -> ItemListContentState.Empty
        itemCount == 0 -> ItemListContentState.Loading
        else -> ItemListContentState.Content
    }
}

@Composable
private fun ItemLoadingContent() {
    // No `testTag` — wrapper PullToRefreshBox in ItemScreenContent owns it.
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
            ItemListItemShimmer(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
            )
        }
    }
}

@Composable
private fun ItemErrorContent() {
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
private fun ItemEmptyContent(isConnected: Boolean) {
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
                    textAlign = TextAlign.Center,
                    fontSize = 96.sp
                )
                val message = if (!isConnected) {
                    stringResource(SharedRes.strings.no_items_available_offline.resourceId)
                } else {
                    stringResource(SharedRes.strings.no_items_available.resourceId)
                }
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
private fun ItemPagedListContent(
    pagedList: LazyPagingItems<ItemSummary>,
    lazyListState: LazyListState,
    inlineAdState: State<InlineFeedAdUiState>,
    onAdAction: (AdAction) -> Unit,
    onItemClick: (Long, String) -> Unit
) {
    val insertIndices by remember(inlineAdState) { derivedStateOf { inlineAdState.value.insertIndices } }
    val adsBeforeCount = insertIndices.size
    val totalCount = pagedList.itemCount + adsBeforeCount

    fun organicItemIndex(displayIndex: Int): Int {
        var shift = 0
        for (idx in insertIndices) {
            if (idx < displayIndex) shift++ else break
        }
        return displayIndex - shift
    }

    fun isAdRow(displayIndex: Int): Boolean {
        return insertIndices.contains(displayIndex)
    }

    fun adOrdinal(displayIndex: Int): Int {
        return insertIndices.indexOf(displayIndex)
    }

    fun peekOrganicItem(displayIndex: Int): ItemSummary? {
        val itemIndex = organicItemIndex(displayIndex)
        if (itemIndex !in 0 until pagedList.itemCount) {
            return null
        }
        return pagedList.peek(itemIndex)
    }

    LazyColumn(
        // No `testTag` — wrapper PullToRefreshBox in ItemScreenContent owns it.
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
                if (isAdRow(displayIndex)) {
                    "item-inline-ad-${adOrdinal(displayIndex)}"
                } else {
                    val itemIndex = organicItemIndex(displayIndex)
                    peekOrganicItem(displayIndex)?.id?.let { id ->
                        "item-$id"
                    } ?: "item-placeholder-$itemIndex"
                }
            },
            contentType = { displayIndex ->
                if (isAdRow(displayIndex)) {
                    "ad"
                } else if (peekOrganicItem(displayIndex) == null) {
                    "placeholder"
                } else {
                    "item"
                }
            }
        ) { displayIndex ->
            if (isAdRow(displayIndex)) {
                val ordinal = adOrdinal(displayIndex)
                ItemInlineAdItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    ordinal = ordinal,
                    adState = inlineAdState,
                    onAdAction = onAdAction,
                )
                return@items
            }
            val itemIndex = organicItemIndex(displayIndex)
            if (itemIndex !in 0 until pagedList.itemCount) {
                return@items
            }
            val item = pagedList[itemIndex] ?: return@items
            ItemListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.ITEM_LIST_ITEM),
                item = item,
                onClick = onItemClick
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
private fun ItemOfflineBanner(isVisible: Boolean) {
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
            text = stringResource(SharedRes.strings.offline_cached_items_info.resourceId),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = spacing.xsmall)
                .background(MaterialTheme.colorScheme.secondary)
        )
    }
}


@TraceRecomposition("ItemInlineAdItem")
@Composable
private fun ItemInlineAdItem(
    ordinal: Int,
    adState: State<InlineFeedAdUiState>,
    onAdAction: (AdAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSlot by remember(adState, ordinal) {
        derivedStateOf {
            val slots = adState.value.slots
            if (ordinal in 0 until slots.size) slots[ordinal] else null
        }
    }
    val activeAd = activeSlot?.ad
    val activeAdId = activeSlot?.adId

    NativeAdCard(
        modifier = modifier,
        ad = activeAd,
        isLoading = activeAd == null,
    )

    val currentOnAdAction by rememberUpdatedState(onAdAction)
    DisposableEffect(ordinal, activeAdId) {
        onDispose {
            activeAdId?.let { adId ->
                currentOnAdAction(
                    AdAction.Release(
                        placement = AdPlacement.ITEM_LIST,
                        slotKey = "inline_$ordinal",
                        adInstanceId = adId,
                        destroy = false,
                    )
                )
            }
        }
    }
}

@Composable
private fun ItemCategoryChips(
    selected: ItemCategory?,
    onSelectedChange: (ItemCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = koinInject<StringProvider>()
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing.small)
    ) {
        item(key = "item-category-all", contentType = "category_chip") {
            FilterChip(
                selected = selected == null,
                onClick = { onSelectedChange(null) },
                label = { Text(stringResource(SharedRes.strings.all.resourceId)) }
            )
        }
        items(
            items = ItemCategory.entries,
            key = { it.name },
            contentType = { "category_chip" }
        ) { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelectedChange(category) },
                label = { Text(category.displayName(sp)) }
            )
        }
    }
}

@Preview
@Composable
private fun ItemScreenPreview() {
    val state = remember { mutableStateOf(ItemState()) }
    RustHubTheme {
        ItemScreen(
            state = state,
            onAction = {},
            onNavigate = {},
            uiEvent = flowOf(UiEvent.Navigate(ItemList)),
            pagedList = flowOf(PagingData.from(emptyList<ItemSummary>())).collectAsLazyPagingItems(),
            adState = remember { mutableStateOf(NativeAdState()) },
            onAdAction = {}
        )
    }
}
