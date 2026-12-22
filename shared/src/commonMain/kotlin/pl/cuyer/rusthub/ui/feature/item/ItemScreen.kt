package pl.cuyer.rusthub.ui.feature.item

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.foundation.lazy.itemsIndexed
import pl.cuyer.rusthub.ui.designsystem.SegmentPosition
import pl.cuyer.rusthub.ui.designsystem.SegmentGap
import pl.cuyer.rusthub.ui.designsystem.AppSegment
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.no_items_available
import pl.cuyer.rusthub.no_items_available_offline
import pl.cuyer.rusthub.offline_cached_items_info
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.scroll_to_top
import pl.cuyer.rusthub.search_items
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.ItemListItem
import pl.cuyer.rusthub.ui.designsystem.ItemListItemShimmer
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.ListAppendState
import pl.cuyer.rusthub.ui.designsystem.ListContentState
import pl.cuyer.rusthub.ui.designsystem.ListEntrance
import pl.cuyer.rusthub.ui.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.ui.designsystem.OfflineCachedBanner
import pl.cuyer.rusthub.ui.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.ui.designsystem.defaultFadeTransition
import pl.cuyer.rusthub.ui.designsystem.listChrome
import pl.cuyer.rusthub.ui.designsystem.listChromeSpacer
import pl.cuyer.rusthub.ui.designsystem.listEntranceNow
import pl.cuyer.rusthub.ui.designsystem.listRowEntrance
import pl.cuyer.rusthub.ui.designsystem.navSharedBounds
import pl.cuyer.rusthub.ui.designsystem.rememberDisplayedListContentState
import pl.cuyer.rusthub.ui.designsystem.rememberPagerSwapGhostRows
import pl.cuyer.rusthub.ui.designsystem.resolveListAppendState
import pl.cuyer.rusthub.ui.designsystem.resolveListContentState
import pl.cuyer.rusthub.ui.designsystem.statusBarProtection
import pl.cuyer.rusthub.ui.testing.TestTags
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.ObserveAppLanguage
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.item.ItemAction
import pl.cuyer.rusthub.presentation.features.item.ItemState
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.ui.util.rememberIsTwoPane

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
    val lazyListState = rememberLazyListState()
    // Shared by the list and the chrome over it, so a drag that starts on the
    // chip row bounces the rows on iOS exactly as one that starts on a row.
    val overscrollEffect = rememberOverscrollEffect()
    val coroutineScope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    var showScrollToTopFab by remember { mutableStateOf(false) }
    val currentOnAction by rememberUpdatedState(onAction)

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > 0
        }
            .distinctUntilChanged()
            .collect { showScrollToTopFab = it }
    }

    ObserveAppLanguage { language ->
        currentOnAction(ItemAction.OnLanguageChange(language))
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
    // Category/search changes rebuild the Pager; the grace period keeps warm
    // rebuilds from crossfading the list to the skeleton and back. The
    // generation key is what the Pager is rebuilt from, so switching between
    // two categories that both read Empty still re-arms it — without it the
    // outgoing category's "no items available" carries over onto an incoming
    // list that is about to fill.
    val listGeneration by remember(state) {
        derivedStateOf { state.value.selectedCategory to state.value.query }
    }
    val displayedContentState = rememberDisplayedListContentState(contentState, listGeneration)
    // The rows rise in once, on the screen's first paint - straight from the
    // cache on most launches, after the skeleton on a cold one. Saveable so a
    // return from item details or from another tab, which recomposes the list
    // with its rows already there, restores the consumed flag and does not
    // stage the arrival again under the shared element flying back into its row.
    var pendingEntrance by rememberSaveable { mutableStateOf(true) }
    // The chrome rides on the rows while there are rows; over a skeleton, an
    // error or an empty state it stays put.
    val chromeModifier = Modifier.listChrome(
        listState = lazyListState.takeIf { displayedContentState == ListContentState.Content },
        overscrollEffect = overscrollEffect,
    )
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
    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(ItemAction.OnError(it)) }
    }

    // Pull-to-refresh: the view model bumps the tick, the paging pipeline does
    // the network work, and the spinner clears when refresh() settles.
    val refreshTick by remember(state) { derivedStateOf { state.value.refreshTick } }
    LaunchedEffect(refreshTick) {
        if (refreshTick > 0) pagedList.refresh()
    }
    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) return@LaunchedEffect
        snapshotFlow { pagedList.loadState.refresh }
            .dropWhile { it !is LoadState.Loading }
            .first { it !is LoadState.Loading }
            .let { settled ->
                currentOnAction(
                    ItemAction.OnRefreshSettled((settled as? LoadState.Error)?.error)
                )
            }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            // Item 0 is the chrome spacer, so the top of the list is also the
            // search bar fully back in place.
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            currentOnAction(ItemAction.OnScrollConsumed)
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
            ItemScreenTopBar(
                modifier = chromeModifier,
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
    ) { innerPadding ->
        ItemScreenContent(
            innerPadding = innerPadding,
            pullToRefreshState = pullToRefreshState,
            contentState = displayedContentState,
            isConnected = isConnected,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pagedContent = { chromeHeight ->
                // Keyless on purpose: the arrival is staged from this
                // composition's first frame, and the flag flipping below must
                // not stage it again.
                val entrance = remember { listEntranceNow(enabled = pendingEntrance) }
                LaunchedEffect(Unit) { pendingEntrance = false }
                // While a Pager rebuild (category/search change) has emptied
                // the live list, the previous rows keep rendering through
                // these accessors so the list never blanks between
                // generations.
                val ghostRows = rememberPagerSwapGhostRows(pagedList)
                val peekListItem = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList.peek(index) }.getOrNull()
                    }
                }
                val getListItem = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList[index] }.getOrNull()
                    }
                }
                ItemPagedListContent(
                    itemCount = ghostRows?.size ?: pagedList.itemCount,
                    appendState = appendState,
                    onRetryAppend = onRetryAppend,
                    peekItem = peekListItem,
                    getItem = getListItem,
                    lazyListState = lazyListState,
                    overscrollEffect = overscrollEffect,
                    chromeHeight = chromeHeight,
                    entrance = entrance,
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
            resourceId = SharedRes.strings.search_items
        )
        ItemCategoryChips(
            selected = selectedCategory,
            onSelectedChange = onCategoryChange,
            modifier = Modifier.padding(horizontal = spacing.xmedium)
        )
        OfflineCachedBanner(
            visible = !isConnected,
            text = stringResource(SharedRes.strings.offline_cached_items_info),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun ItemScreenContent(
    innerPadding: PaddingValues,
    pullToRefreshState: PullToRefreshState,
    contentState: ListContentState,
    isConnected: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    pagedContent: @Composable (chromeHeight: Dp) -> Unit,
) {
    // The chrome sits in the Scaffold's top-bar slot at its full height and
    // slides over this box (see Modifier.listChrome), so the box is not padded
    // below it: each list opens with a spacer this tall instead, and the pull
    // indicator is pushed under the chrome rather than appearing beneath the
    // search bar. Read here, in composition, because the height only changes
    // when the chrome's content does (the offline banner), never per frame.
    val chromeHeight = innerPadding.calculateTopPadding()
    AppPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicatorPadding = PaddingValues(top = chromeHeight),
        // No ITEM_LIST tag here: the four LazyColumns below each carry it, and
        // tagging this outer Box too gave UIAutomator two matches for
        // By.res(ITEM_LIST). Resolving to this one - which does not scroll -
        // turns the benchmark's scroll into a silent no-op.
        modifier = Modifier
            .padding(bottom = innerPadding.calculateBottomPadding())
            .consumeWindowInsets(innerPadding)
            .fillMaxSize(),
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "ItemContentTransition"
        ) { state ->
            when (state) {
                ListContentState.Loading -> ItemLoadingContent(chromeHeight = chromeHeight)
                ListContentState.Error -> ItemErrorContent(
                    chromeHeight = chromeHeight,
                    onRetry = onRefresh,
                )
                ListContentState.Empty -> ItemEmptyContent(
                    chromeHeight = chromeHeight,
                    isConnected = isConnected,
                    onRetry = onRefresh,
                )
                ListContentState.Content -> pagedContent(chromeHeight)
            }
        }
    }
}

@Composable
private fun ItemLoadingContent(chromeHeight: Dp) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        // No window inset here, in this list or its three siblings. The pull-to-
        // refresh box above already applies and consumes the Scaffold's
        // innerPadding, and `asPaddingValues()` reads the *raw* inset - it is
        // blind to `consumeWindowInsets` - so adding it again put a dead
        // nav-bar-tall strip under the last row. `safeDrawing` also includes the
        // soft keyboard, and this screen hosts a search field: focusing search
        // inflated the list's bottom padding by a keyboard height.
        contentPadding = PaddingValues(bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listChromeSpacer(chromeHeight)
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
private fun ItemErrorContent(chromeHeight: Dp, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        contentPadding = PaddingValues(bottom = spacing.medium),
    ) {
        listChromeSpacer(chromeHeight)
        item(key = "error", contentType = "error") {
            // Viewport-tall so the message sits at rest, inset at the bottom by
            // the chrome's height so it is centred in the part of the viewport
            // the chrome does not cover.
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(bottom = chromeHeight),
                contentAlignment = Alignment.Center,
            ) {
                ItemStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops),
                    onRetry = onRetry,
                )
            }
        }
    }
}

@Composable
private fun ItemEmptyContent(chromeHeight: Dp, isConnected: Boolean, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
        contentPadding = PaddingValues(bottom = spacing.medium),
    ) {
        listChromeSpacer(chromeHeight)
        item(key = "empty", contentType = "empty") {
            Box(
                modifier = Modifier
                    .fillParentMaxSize()
                    .padding(bottom = chromeHeight),
                contentAlignment = Alignment.Center,
            ) {
                val message = if (!isConnected) {
                    stringResource(SharedRes.strings.no_items_available_offline)
                } else {
                    stringResource(SharedRes.strings.no_items_available)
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
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh))
        }
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun ItemPagedListContent(
    itemCount: Int,
    appendState: State<ListAppendState>,
    onRetryAppend: () -> Unit,
    peekItem: (Int) -> ItemSummary?,
    getItem: (Int) -> ItemSummary?,
    lazyListState: LazyListState,
    overscrollEffect: OverscrollEffect?,
    chromeHeight: Dp,
    entrance: ListEntrance?,
    onItemClick: (Long, String, String?) -> Unit
) {
    // Shared elements are disabled in the two-pane list-detail layout where
    // both ends of the transition are visible at the same time.
        val isTwoPane = rememberIsTwoPane()
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.ITEM_LIST),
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
                    .listRowEntrance(entrance, itemIndex)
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
private fun ItemCategoryChips(
    selected: ItemCategory?,
    onSelectedChange: (ItemCategory?) -> Unit,
    modifier: Modifier = Modifier
) {
    val sp = koinInject<StringProvider>()
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SegmentGap)
    ) {
        // One connected group (Expressive), scrolling: the ends carry the
        // rounding, the joins stay tight, the selected segment morphs.
        item(key = "item-category-all", contentType = "category_chip") {
            AppSegment(
                checked = selected == null,
                onClick = { onSelectedChange(null) },
                position = SegmentPosition.LEADING,
            ) {
                Text(stringResource(SharedRes.strings.all))
            }
        }
        itemsIndexed(
            items = ItemCategory.entries,
            key = { _, it -> it.name },
            contentType = { _, _ -> "category_chip" }
        ) { index, category ->
            AppSegment(
                checked = selected == category,
                onClick = { onSelectedChange(category) },
                // The "All" segment leads, so the last entry trails.
                position = if (index == ItemCategory.entries.lastIndex) SegmentPosition.TRAILING else SegmentPosition.MIDDLE,
            ) {
                Text(category.displayName(sp))
            }
        }
    }
}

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
