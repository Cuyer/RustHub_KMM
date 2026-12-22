package pl.cuyer.rusthub.ui.feature.monument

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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.error_oops
import pl.cuyer.rusthub.no_monuments_available
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.scroll_to_top
import pl.cuyer.rusthub.search_monuments
import pl.cuyer.rusthub.ui.designsystem.AppFilledButton
import pl.cuyer.rusthub.ui.designsystem.AppListItemDefaults
import pl.cuyer.rusthub.ui.designsystem.AppPullToRefreshBox
import pl.cuyer.rusthub.ui.designsystem.ListAppendFooter
import pl.cuyer.rusthub.ui.designsystem.ListAppendState
import pl.cuyer.rusthub.ui.designsystem.ListContentState
import pl.cuyer.rusthub.ui.designsystem.ListEntrance
import pl.cuyer.rusthub.ui.designsystem.ListScreenScrollToTopFab
import pl.cuyer.rusthub.ui.designsystem.MonumentListItem
import pl.cuyer.rusthub.ui.designsystem.MonumentListItemShimmer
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
import pl.cuyer.rusthub.ui.theme.spacing
import pl.cuyer.rusthub.ui.util.ObserveAppLanguage
import pl.cuyer.rusthub.ui.util.rememberIsTwoPane
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.monument.MonumentAction
import pl.cuyer.rusthub.presentation.features.monument.MonumentState
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.util.StringProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private val SinglePaneListMaxWidth = 720.dp

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun MonumentScreen(
    state: State<MonumentState>,
    onAction: (MonumentAction) -> Unit,
    pagedList: LazyPagingItems<Monument>,
) {
    val searchQueryUi by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedType by remember(state) { derivedStateOf { state.value.selectedType } }
    val syncState by remember(state) { derivedStateOf { state.value.syncState } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val scrollToIndex by remember(state) { derivedStateOf { state.value.scrollToIndex } }
    val textFieldState = rememberTextFieldState("")
    val lazyListState = rememberLazyListState()
    // Shared by the list and the chrome over it, so a drag that starts on the
    // chip row bounces the rows on iOS exactly as one that starts on a row.
    val overscrollEffect = rememberOverscrollEffect()
    val coroutineScope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    var showScrollToTopFab by remember { mutableStateOf(false) }
    val currentOnAction by rememberUpdatedState(onAction)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        currentOnAction(MonumentAction.OnForeground)
    }

    ObserveAppLanguage { language ->
        currentOnAction(MonumentAction.OnLanguageChange(language))
    }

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
    val refreshError by remember(pagedList, syncState) {
        derivedStateOf {
            if (syncState == MonumentSyncState.PENDING) {
                null
            } else {
                (pagedList.loadState.refresh as? LoadState.Error)?.error
            }
        }
    }
    val contentState by remember(pagedList, syncState, isRefreshing) {
        derivedStateOf {
            if (syncState == MonumentSyncState.PENDING && !isRefreshing && pagedList.itemCount == 0) {
                ListContentState.Loading
            } else {
                val loadState = pagedList.loadState
                resolveListContentState(
                    itemCount = pagedList.itemCount,
                    refresh = loadState.refresh,
                    append = loadState.append,
                )
            }
        }
    }
    // Type/search changes rebuild the Pager; the grace period keeps warm
    // rebuilds from crossfading the list to the skeleton and back.
    val displayedContentState = rememberDisplayedListContentState(contentState)
    // The rows rise in once, on the screen's first paint - straight from the
    // cache on most visits, after the skeleton on a cold one. Saveable so a
    // return from monument details or from another tab, which recomposes the
    // list with its rows already there, restores the consumed flag and does not
    // stage the arrival again under the shared element flying back into its row.
    var pendingEntrance by rememberSaveable { mutableStateOf(true) }
    // The chrome rides on the rows while there are rows; over a skeleton, an
    // error or an empty state it stays put.
    val chromeModifier = Modifier.listChrome(
        listState = lazyListState.takeIf { displayedContentState == ListContentState.Content },
        overscrollEffect = overscrollEffect,
    )
    val onRefresh = remember(pagedList) {
        {
            currentOnAction(MonumentAction.OnRefresh)
            pagedList.refresh()
        }
    }
    val onSearchTriggered = remember(textFieldState) {
        { currentOnAction(MonumentAction.OnSearch(textFieldState.text.toString())) }
    }
    val onDeleteSearchQuery = remember {
        { query: String ->
            if (query.isBlank()) currentOnAction(MonumentAction.DeleteSearchQueries)
            else currentOnAction(MonumentAction.DeleteSearchQueryByQuery(query))
        }
    }
    val onClearSearchQuery = remember { { currentOnAction(MonumentAction.OnClearSearchQuery) } }
    val onTypeChange = remember {
        { type: MonumentType? -> currentOnAction(MonumentAction.OnTypeChange(type)) }
    }
    val onMonumentClick = remember {
        { slug: String -> currentOnAction(MonumentAction.OnMonumentClick(slug)) }
    }
    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(MonumentAction.OnError(it)) }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            // Item 0 is the chrome spacer, so the top of the list is also the
            // search bar fully back in place.
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            currentOnAction(MonumentAction.OnScrollConsumed)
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
            MonumentScreenTopBar(
                modifier = chromeModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedType = selectedType,
                onSearchTriggered = onSearchTriggered,
                onDeleteSearchQuery = onDeleteSearchQuery,
                onClearSearchQuery = onClearSearchQuery,
                onTypeChange = onTypeChange
            )
        },
    ) { innerPadding ->
        MonumentScreenContent(
            innerPadding = innerPadding,
            pullToRefreshState = pullToRefreshState,
            contentState = displayedContentState,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pagedContent = { chromeHeight ->
                // Keyless on purpose: the arrival is staged from this
                // composition's first frame, and the flag flipping below must
                // not stage it again.
                val entrance = remember { listEntranceNow(enabled = pendingEntrance) }
                LaunchedEffect(Unit) { pendingEntrance = false }
                // While a Pager rebuild (type/search change) has emptied the
                // live list, the previous rows keep rendering through these
                // accessors so the list never blanks between generations.
                val ghostRows = rememberPagerSwapGhostRows(pagedList)
                val peekMonument = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList.peek(index) }.getOrNull()
                    }
                }
                val getMonument = remember(pagedList, ghostRows) {
                    { index: Int ->
                        ghostRows?.getOrNull(index)
                            ?: runCatching { pagedList[index] }.getOrNull()
                    }
                }
                MonumentPagedListContent(
                    itemCount = ghostRows?.size ?: pagedList.itemCount,
                    appendState = appendState,
                    onRetryAppend = onRetryAppend,
                    peekItem = peekMonument,
                    getItem = getMonument,
                    lazyListState = lazyListState,
                    overscrollEffect = overscrollEffect,
                    chromeHeight = chromeHeight,
                    entrance = entrance,
                    onMonumentClick = onMonumentClick,
                )
            },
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
            searchQueryUi = searchQueryUi,
            onDelete = onDeleteSearchQuery,
            onClearSearchQuery = onClearSearchQuery,
            resourceId = SharedRes.strings.search_monuments,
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
@OptIn(ExperimentalMaterial3Api::class)
private fun MonumentScreenContent(
    innerPadding: PaddingValues,
    pullToRefreshState: PullToRefreshState,
    contentState: ListContentState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    pagedContent: @Composable (chromeHeight: Dp) -> Unit,
) {
    // The chrome sits in the Scaffold's top-bar slot at its full height and
    // slides over this box (see Modifier.listChrome), so the box is not padded
    // below it: each list opens with a spacer this tall instead, and the pull
    // indicator is pushed under the chrome rather than appearing beneath the
    // search bar. Read here, in composition, because the height only changes
    // when the chrome's content does, never per frame.
    val chromeHeight = innerPadding.calculateTopPadding()
    AppPullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicatorPadding = PaddingValues(top = chromeHeight),
        modifier = Modifier
            .padding(bottom = innerPadding.calculateBottomPadding())
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST)
    ) {
        val fadeTransition = defaultFadeTransition()
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { fadeTransition },
            label = "MonumentContentTransition"
        ) { state ->
            when (state) {
                ListContentState.Loading -> MonumentPendingSyncContent(chromeHeight = chromeHeight)
                ListContentState.Error -> MonumentErrorContent(
                    chromeHeight = chromeHeight,
                    onRetry = onRefresh,
                )
                ListContentState.Empty -> MonumentEmptyContent(
                    chromeHeight = chromeHeight,
                    onRetry = onRefresh,
                )
                ListContentState.Content -> {
                    pagedContent(chromeHeight)
                }
            }
        }
    }
}

@Composable
private fun MonumentPendingSyncContent(chromeHeight: Dp) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
        contentPadding = PaddingValues(
            top = spacing.none,
            // No window inset: the Scaffold's innerPadding is applied and
            // consumed above, and asPaddingValues() reads the raw inset either
            // way, so this added the nav bar twice. safeDrawing also carries the
            // IME, which this screen's search field then inflated the list by.
            bottom = spacing.medium,
            start = spacing.none,
            end = spacing.none
        ),
        verticalArrangement = Arrangement.spacedBy(AppListItemDefaults.Gap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        listChromeSpacer(chromeHeight)
        items(
            count = 8,
            key = { it },
            contentType = { "shimmer" }
        ) {
            MonumentListItemShimmer(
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
private fun MonumentErrorContent(chromeHeight: Dp, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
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
                MonumentStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops),
                    onRetry = onRetry,
                )
            }
        }
    }
}

@Composable
private fun MonumentEmptyContent(chromeHeight: Dp, onRetry: () -> Unit) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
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
                MonumentStateMessage(
                    icon = "( •_•)?",
                    message = stringResource(SharedRes.strings.no_monuments_available),
                    onRetry = onRetry,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonumentStateMessage(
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
            // Decorative kaomoji. Without this a screen reader opens the state
            // with "left parenthesis, multiplication sign, underscore..."
            // before reaching the message that explains what happened.
            modifier = Modifier.clearAndSetSemantics {},
            text = icon,
            style = MaterialTheme.typography.displayLargeEmphasized,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AppFilledButton(onClick = onRetry) {
            Text(stringResource(SharedRes.strings.refresh))
        }
    }
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
private fun MonumentPagedListContent(
    itemCount: Int,
    appendState: State<ListAppendState>,
    onRetryAppend: () -> Unit,
    peekItem: (Int) -> Monument?,
    getItem: (Int) -> Monument?,
    lazyListState: LazyListState,
    overscrollEffect: OverscrollEffect?,
    chromeHeight: Dp,
    entrance: ListEntrance?,
    onMonumentClick: (String) -> Unit
) {
    val stringProvider = koinInject<StringProvider>()
    // Shared elements are disabled in the two-pane list-detail layout where
    // both ends of the transition are visible at the same time.
    val isTwoPane = rememberIsTwoPane()
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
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
                val monument = if (itemIndex in 0 until itemCount) peekItem(itemIndex) else null
                monument?.let {
                    it.slug ?: "${it.name.orEmpty()}|${it.iconUrl.orEmpty()}"
                } ?: "monument-placeholder-$itemIndex"
            },
            contentType = { itemIndex ->
                if (itemIndex in 0 until itemCount && peekItem(itemIndex) != null) "item" else "placeholder"
            }
        ) { itemIndex ->
            val monument = getItem(itemIndex)
            if (monument == null) {
                MonumentListItemShimmer(
                    modifier = Modifier
                        .widthIn(max = SinglePaneListMaxWidth)
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium)
                )
                return@items
            }

            MonumentListItem(
                modifier = Modifier
                    .widthIn(max = SinglePaneListMaxWidth)
                    .fillMaxWidth()
                    .animateItem()
                    .listRowEntrance(entrance, itemIndex)
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.MONUMENT_LIST_ITEM),
                // Keyed on the slug, not on the icon URL the item list keys on: the
                // MonumentDetails destination carries nothing but the slug, so the slug is the
                // only identity the receiving screen holds on the transition's first frame.
                // Gated on it being present as well as on the pane count - a row without a slug
                // cannot be opened at all, and two of them would otherwise register the same
                // "monument-image-null" key twice in one scope.
                imageModifier = Modifier.navSharedBounds(
                    key = "monument-image-${monument.slug}",
                    enabled = !isTwoPane && monument.slug != null,
                ),
                monument = monument,
                typeLabel = monument.attributes?.type?.displayName(stringProvider),
                onClick = onMonumentClick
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
private fun MonumentTypeChips(
    selected: MonumentType?,
    onSelectedChange: (MonumentType?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sp = koinInject<StringProvider>()
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SegmentGap)
    ) {
        // One connected group (Expressive), scrolling: the ends carry the
        // rounding, the joins stay tight, the selected segment morphs.
        item(key = "monument-type-all", contentType = "type_chip") {
            AppSegment(
                checked = selected == null,
                onClick = { onSelectedChange(null) },
                position = SegmentPosition.LEADING,
            ) {
                Text(stringResource(SharedRes.strings.all))
            }
        }
        itemsIndexed(
            items = MonumentType.entries,
            key = { _, it -> it.name },
            contentType = { _, _ -> "type_chip" }
        ) { index, type ->
            AppSegment(
                checked = selected == type,
                onClick = { onSelectedChange(type) },
                // The "All" segment leads, so the last entry trails.
                position = if (index == MonumentType.entries.lastIndex) SegmentPosition.TRAILING else SegmentPosition.MIDDLE,
            ) {
                Text(type.displayName(sp))
            }
        }
    }
}
