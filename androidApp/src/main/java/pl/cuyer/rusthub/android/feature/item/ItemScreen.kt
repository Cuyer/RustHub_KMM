package pl.cuyer.rusthub.android.feature.item

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.designsystem.AppFilledButton
import pl.cuyer.rusthub.android.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.android.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.android.designsystem.ItemListItem
import pl.cuyer.rusthub.android.designsystem.ItemListItemShimmer
import pl.cuyer.rusthub.android.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.android.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.designsystem.animateReveal
import pl.cuyer.rusthub.android.designsystem.animateScrollToTopWithSearchBar
import pl.cuyer.rusthub.android.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.android.designsystem.navSharedBounds
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.android.util.composeUtil.rememberCurrentLanguage
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.item.ItemAction
import pl.cuyer.rusthub.presentation.features.item.ItemState
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage

private val SinglePaneListMaxWidth = 720.dp

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class,
    ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun ItemScreen(
    state: State<ItemState>,
    onAction: (ItemAction) -> Unit,
    pagedList: LazyPagingItems<ItemSummary>
) {
    val searchQueryUi by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedCategory by remember(state) { derivedStateOf { state.value.selectedCategory } }
    val isConnected by remember(state) { derivedStateOf { state.value.isConnected } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val scrollToIndex by remember(state) { derivedStateOf { state.value.scrollToIndex } }
    val textFieldState = rememberTextFieldState()
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val searchBarRevealSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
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
    val currentOnAction by rememberUpdatedState(onAction)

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
            currentOnAction(ItemAction.OnLanguageChange(currentLanguage))
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentOnAction(ItemAction.OnLanguageChange(getCurrentAppLanguage()))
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
            resolveItemListContentState(
                itemCount = pagedList.itemCount,
                refresh = loadState.refresh,
                append = loadState.append,
            )
        }
    }
    val onRefresh = remember { { currentOnAction(ItemAction.OnRefresh) } }
    val onSearchTriggered = remember(textFieldState) {
        { currentOnAction(ItemAction.OnSearch(textFieldState.text.toString())) }
    }
    val onDeleteSearchQuery = remember {
        { query: String ->
            if (query.isBlank()) currentOnAction(ItemAction.DeleteSearchQueries)
            else currentOnAction(ItemAction.DeleteSearchQueryByQuery(query))
        }
    }
    val onClearSearchQuery = remember { { currentOnAction(ItemAction.OnClearSearchQuery) } }
    val onCategoryChange = remember {
        { category: ItemCategory? -> currentOnAction(ItemAction.OnCategoryChange(category)) }
    }
    val onItemClick = remember {
        { id: Long, name: String, image: String? ->
            currentOnAction(ItemAction.OnItemClick(id, name, image))
        }
    }
    val peekListItem = remember(pagedList) {
        { index: Int -> runCatching { pagedList.peek(index) }.getOrNull() }
    }
    val getListItem = remember(pagedList) {
        { index: Int -> runCatching { pagedList[index] }.getOrNull() }
    }

    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(ItemAction.OnError(it)) }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            scrollBehavior.animateReveal(searchBarRevealSpec)
            currentOnAction(ItemAction.OnScrollConsumed)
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
            ItemScreenTopBar(
                modifier = topBarModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedCategory = selectedCategory,
                isConnected = isConnected,
                onSearchTriggered = onSearchTriggered,
                onDeleteSearchQuery = onDeleteSearchQuery,
                onClearSearchQuery = onClearSearchQuery,
                onCategoryChange = onCategoryChange
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        ItemScreenContent(
            innerPadding = innerPadding,
            pullToRefreshState = pullToRefreshState,
            contentState = contentState,
            isConnected = isConnected,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pagedContent = {
                ItemPagedListContent(
                    itemCount = itemCount,
                    appendLoadingState = appendLoadingState,
                    peekItem = peekListItem,
                    getItem = getListItem,
                    lazyListState = lazyListState,
                    onItemClick = onItemClick
                )
            },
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
        OfflineCachedBanner(
            visible = !isConnected,
            text = stringResource(SharedRes.strings.offline_cached_items_info.resourceId),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ItemScreenContent(
    innerPadding: PaddingValues,
    pullToRefreshState: PullToRefreshState,
    contentState: ItemListContentState,
    isConnected: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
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
            .testTag(TestTags.ITEM_LIST),
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ItemContentTransition"
        ) { state ->
            when (state) {
                ItemListContentState.Loading -> ItemLoadingContent()
                ItemListContentState.Error -> ItemErrorContent(onRetry = onRefresh)
                ItemListContentState.Empty -> ItemEmptyContent(
                    isConnected = isConnected,
                    onRetry = onRefresh,
                )
                ItemListContentState.Content -> pagedContent()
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
    return when (itemCount) {
        0 if refresh is LoadState.Loading -> ItemListContentState.Loading
        0 if refresh is LoadState.Error -> ItemListContentState.Error
        0 if refresh is LoadState.NotLoading &&
                append.endOfPaginationReached -> ItemListContentState.Empty
        0 -> ItemListContentState.Loading
        else -> ItemListContentState.Content
    }
}

@Composable
private fun ItemLoadingContent() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        contentPadding = PaddingValues(
            top = spacing.none,
            bottom = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding(),
            start = spacing.none,
            end = spacing.none
        ),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(
            count = 8,
            key = { it },
            contentType = { "shimmer" }
        ) {
            ItemListItemShimmer(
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
private fun ItemErrorContent(onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "error", contentType = "error") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                ItemStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops.resourceId),
                    onRetry = onRetry,
                )
            }
        }
    }
}

@Composable
private fun ItemEmptyContent(isConnected: Boolean, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "empty", contentType = "empty") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                val message = if (!isConnected) {
                    stringResource(SharedRes.strings.no_items_available_offline.resourceId)
                } else {
                    stringResource(SharedRes.strings.no_items_available.resourceId)
                }
                ItemStateMessage(
                    icon = "( •_•)?",
                    message = message,
                    onRetry = onRetry,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemStateMessage(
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

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun ItemPagedListContent(
    itemCount: Int,
    appendLoadingState: State<Boolean>,
    peekItem: (Int) -> ItemSummary?,
    getItem: (Int) -> ItemSummary?,
    lazyListState: LazyListState,
    onItemClick: (Long, String, String?) -> Unit
) {
    // Shared elements are disabled in the two-pane list-detail layout where
    // both ends of the transition are visible at the same time.
    val activity = LocalActivity.current
    val isTwoPane = activity?.let {
        calculateWindowSizeClass(it).widthSizeClass >= WindowWidthSizeClass.Expanded
    } ?: false
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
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
                item?.id?.let { "item-$it" } ?: "item-placeholder-$itemIndex"
            },
            contentType = { itemIndex ->
                if (itemIndex in 0 until itemCount && peekItem(itemIndex) != null) "item" else "placeholder"
            }
        ) { itemIndex ->
            val item = getItem(itemIndex)
            if (item == null) {
                ItemListItemShimmer(
                    modifier = Modifier
                        .widthIn(max = SinglePaneListMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                )
                return@items
            }

            ItemListItem(
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.ITEM_LIST_ITEM),
                imageModifier = Modifier.navSharedBounds(
                    key = "item-image-${item.image}",
                    enabled = !isTwoPane,
                ),
                item = item,
                onClick = onItemClick
            )
        }
        item(key = "append", contentType = "append") {
            ItemAppendLoadingItem(appendLoadingState = appendLoadingState)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ItemAppendLoadingItem(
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
                shapes = FilterChipDefaults.shapes(),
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
                shapes = FilterChipDefaults.shapes(),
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
            pagedList = flowOf(PagingData.from(emptyList<ItemSummary>())).collectAsLazyPagingItems()
        )
    }
}
