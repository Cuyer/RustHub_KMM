package pl.cuyer.rusthub.android.feature.monument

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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
import pl.cuyer.rusthub.android.ads.RemoveAdsOfferDialog
import pl.cuyer.rusthub.android.ads.bannerAdUnitId
import pl.cuyer.rusthub.android.designsystem.MonumentListItem
import pl.cuyer.rusthub.android.designsystem.MonumentListItemShimmer
import pl.cuyer.rusthub.android.designsystem.RustSearchBarTopAppBar
import pl.cuyer.rusthub.android.designsystem.animateReveal
import pl.cuyer.rusthub.android.designsystem.animateScrollToTopWithSearchBar
import pl.cuyer.rusthub.android.testing.TestTags
import pl.cuyer.rusthub.android.theme.spacing
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.InlineFeedAdUiState
import pl.cuyer.rusthub.presentation.features.ads.NativeAdState
import pl.cuyer.rusthub.presentation.features.monument.MonumentAction
import pl.cuyer.rusthub.presentation.features.monument.MonumentState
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
    adState: State<NativeAdState>,
    onAdAction: (AdAction) -> Unit,
) {
    val searchQueryUi by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedType by remember(state) { derivedStateOf { state.value.selectedType } }
    val syncState by remember(state) { derivedStateOf { state.value.syncState } }
    val isRefreshing by remember(state) { derivedStateOf { state.value.isRefreshing } }
    val scrollToIndex by remember(state) { derivedStateOf { state.value.scrollToIndex } }
    val textFieldState = rememberTextFieldState("")
    val scrollBehavior = SearchBarDefaults.enterAlwaysSearchBarScrollBehavior()
    val lazyListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()
    var showScrollToTopFab by remember { mutableStateOf(false) }
    // Create the search bar behavior modifier once per scrollBehavior to avoid recreating
    // a new Modifier on every composition which would force MonumentScreenTopBar to
    // recompose unnecessarily.
    val topBarModifier = remember(scrollBehavior) {
        with(scrollBehavior) { Modifier.searchBarScrollBehavior() }
    }
    val currentOnAction by rememberUpdatedState(onAction)
    val currentOnAdAction by rememberUpdatedState(onAdAction)

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            lazyListState.firstVisibleItemIndex > 0 ||
                lazyListState.firstVisibleItemScrollOffset > 0
        }
            .distinctUntilChanged()
            .collect { showScrollToTopFab = it }
    }

    // Keep inline ad state as State wrapper to avoid dereferencing the whole object here.
    val inlineAdStateState = remember(adState) { derivedStateOf { adState.value.inlineFeedAd } }
    val showRemoveAdsOffer by remember(adState) { derivedStateOf { adState.value.showRemoveAdsOffer } }
    val isRewardedAdReady by remember(adState) { derivedStateOf { adState.value.isRewardedAdReady } }
    if (showRemoveAdsOffer) {
        RemoveAdsOfferDialog(isAdReady = isRewardedAdReady, onAction = onAdAction)
    }
    val itemCount by remember(pagedList) { derivedStateOf { pagedList.itemCount } }
    val refreshNotLoading by remember(pagedList) {
        derivedStateOf { pagedList.loadState.refresh is LoadState.NotLoading }
    }
    val appendLoadingState = remember(pagedList) {
        derivedStateOf { pagedList.loadState.append is LoadState.Loading }
    }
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
            if (syncState == MonumentSyncState.PENDING && !isRefreshing) {
                MonumentListContentState.Loading
            } else {
                val loadState = pagedList.loadState
                resolveMonumentListContentState(
                    itemCount = pagedList.itemCount,
                    refresh = loadState.refresh,
                    append = loadState.append,
                )
            }
        }
    }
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
    val onListAdAction = remember { { action: AdAction -> currentOnAdAction(action) } }
    val peekMonument = remember(pagedList) {
        { index: Int -> runCatching { pagedList.peek(index) }.getOrNull() }
    }
    val getMonument = remember(pagedList) {
        { index: Int -> runCatching { pagedList[index] }.getOrNull() }
    }

    LaunchedEffect(itemCount, refreshNotLoading) {
        currentOnAdAction(
            AdAction.OnInlineFeedSnapshot(
                placement = AdPlacement.MONUMENT_LIST,
                organicItemCount = itemCount,
                refreshNotLoading = refreshNotLoading,
            )
        )
    }

    LaunchedEffect(refreshError) {
        refreshError?.let { currentOnAction(MonumentAction.OnError(it)) }
    }

    LaunchedEffect(scrollToIndex) {
        scrollToIndex?.let { index ->
            lazyListState.scrollToItem(index.coerceAtLeast(0))
            scrollBehavior.animateReveal()
            currentOnAction(MonumentAction.OnScrollConsumed)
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
                        lazyListState.animateScrollToTopWithSearchBar(scrollBehavior)
                    }
                }
            )
        },
        topBar = {
            MonumentScreenTopBar(
                modifier = topBarModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedType = selectedType,
                onSearchTriggered = onSearchTriggered,
                onDeleteSearchQuery = onDeleteSearchQuery,
                onClearSearchQuery = onClearSearchQuery,
                onTypeChange = onTypeChange
            )
        },
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        MonumentScreenContent(
            innerPadding = innerPadding,
            pullToRefreshState = pullToRefreshState,
            contentState = contentState,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            pagedContent = {
                MonumentPagedListContent(
                    itemCount = itemCount,
                    appendLoadingState = appendLoadingState,
                    peekItem = peekMonument,
                    getItem = getMonument,
                    lazyListState = lazyListState,
                    inlineAdState = inlineAdStateState,
                    onAdAction = onListAdAction,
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
    pullToRefreshState: PullToRefreshState,
    contentState: MonumentListContentState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    pagedContent: @Composable () -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        modifier = Modifier
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST)
    ) {
        AnimatedContent(
            targetState = contentState,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(animationSpec = tween(300)) togetherWith
                    fadeOut(animationSpec = tween(300))
            },
            label = "MonumentContentTransition"
        ) { state ->
            when (state) {
                MonumentListContentState.Loading -> MonumentPendingSyncContent()
                MonumentListContentState.Error -> MonumentErrorContent()
                MonumentListContentState.Empty -> MonumentEmptyContent()
                MonumentListContentState.Content -> {
                    pagedContent()
                }
            }
        }
    }
}

private enum class MonumentListContentState {
    Loading,
    Error,
    Empty,
    Content
}

private data class MonumentInlineAdMapping(
    private val indices: ImmutableList<Int>,
    private val adSet: Set<Int>,
    private val ordinalMap: Map<Int, Int>
) {
    val adsBeforeCount: Int = indices.size

    fun isAd(displayIndex: Int): Boolean = displayIndex in adSet

    fun getOrdinal(displayIndex: Int): Int = ordinalMap[displayIndex] ?: -1

    fun getOrganicIndex(displayIndex: Int): Int {
        var shift = 0
        for (index in indices) {
            if (index < displayIndex) shift++ else break
        }
        return displayIndex - shift
    }

    companion object {
        fun from(indices: ImmutableList<Int>): MonumentInlineAdMapping {
            return MonumentInlineAdMapping(
                indices = indices,
                adSet = indices.toSet(),
                ordinalMap = indices.withIndex().associate { it.value to it.index }
            )
        }
    }
}

private fun resolveMonumentListContentState(
    itemCount: Int,
    refresh: LoadState,
    append: LoadState,
): MonumentListContentState {
    return when (itemCount) {
        0 if refresh is LoadState.Loading -> MonumentListContentState.Loading
        0 if refresh is LoadState.Error -> MonumentListContentState.Error
        0 if refresh is LoadState.NotLoading &&
                append.endOfPaginationReached -> MonumentListContentState.Empty
        0 -> MonumentListContentState.Loading
        else -> MonumentListContentState.Content
    }
}

@Composable
private fun MonumentPendingSyncContent() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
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
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "error", contentType = "error") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                MonumentStateMessage(
                    icon = "(×_×)",
                    message = stringResource(SharedRes.strings.error_oops.resourceId),
                )
            }
        }
    }
}

@Composable
private fun MonumentEmptyContent() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
    ) {
        item(key = "empty", contentType = "empty") {
            Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                MonumentStateMessage(
                    icon = "( •_•)?",
                    message = stringResource(SharedRes.strings.no_monuments_available.resourceId),
                )
            }
        }
    }
}

@Composable
private fun MonumentStateMessage(
    icon: String,
    message: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.headlineLarge,
            fontSize = 96.sp,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun MonumentPagedListContent(
    itemCount: Int,
    appendLoadingState: State<Boolean>,
    peekItem: (Int) -> Monument?,
    getItem: (Int) -> Monument?,
    lazyListState: LazyListState,
    inlineAdState: State<InlineFeedAdUiState>,
    onAdAction: (AdAction) -> Unit,
    onMonumentClick: (String) -> Unit
) {
    val insertIndices by remember(inlineAdState) {
        derivedStateOf { inlineAdState.value.insertIndices }
    }
    val adMapping = remember(insertIndices) {
        MonumentInlineAdMapping.from(insertIndices)
    }

    val totalCount = itemCount + adMapping.adsBeforeCount

    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .testTag(TestTags.MONUMENT_LIST),
        // 2. Defer inset reading to the layout phase to prevent list recomposition
        contentPadding = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues(),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(
            count = totalCount,
            key = { displayIndex ->
                if (adMapping.isAd(displayIndex)) {
                    "monument-inline-ad-${adMapping.getOrdinal(displayIndex)}"
                } else {
                    val itemIndex = adMapping.getOrganicIndex(displayIndex)
                    val monument = if (itemIndex in 0 until itemCount) peekItem(itemIndex) else null
                    monument?.let {
                        it.slug ?: "${it.name.orEmpty()}|${it.iconUrl.orEmpty()}"
                    } ?: "monument-placeholder-$itemIndex"
                }
            },
            contentType = { displayIndex ->
                if (adMapping.isAd(displayIndex)) {
                    "ad"
                } else {
                    val itemIndex = adMapping.getOrganicIndex(displayIndex)
                    if (itemIndex in 0 until itemCount && peekItem(itemIndex) != null) "item" else "placeholder"
                }
            }
        ) { displayIndex ->
            if (adMapping.isAd(displayIndex)) {
                MonumentInlineAdItem(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.xmedium),
                    ordinal = adMapping.getOrdinal(displayIndex),
                    adState = inlineAdState,
                    onAdAction = onAdAction,
                )
                return@items
            }

            val itemIndex = adMapping.getOrganicIndex(displayIndex)
            if (itemIndex !in 0 until itemCount) return@items

            val monument = getItem(itemIndex) ?: return@items

            MonumentListItem(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .padding(horizontal = spacing.xmedium)
                    .testTag(TestTags.MONUMENT_LIST_ITEM),
                monument = monument,
                onClick = onMonumentClick
            )
        }
        item(key = "append", contentType = "append") {
            MonumentAppendLoadingItem(appendLoadingState = appendLoadingState)
        }
    }
}

@Composable
private fun MonumentAppendLoadingItem(
    appendLoadingState: State<Boolean>,
) {
    if (!appendLoadingState.value) return

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun MonumentInlineAdItem(
    ordinal: Int,
    adState: State<InlineFeedAdUiState>,
    onAdAction: (AdAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSlot by remember(ordinal) {
        derivedStateOf { adState.value.slots[ordinal] }
    }
    val hasFailed by remember { derivedStateOf { adState.value.hasFailed } }
    val activeAd = activeSlot?.ad
    val activeAdId = activeSlot?.adId

    NativeAdCard(
        modifier = modifier,
        nativeAd = activeAd?.nativeAd,
        adId = activeAdId,
        isLoading = activeAd == null && !hasFailed,
        hasFailed = hasFailed,
        bannerAdUnitId = AdPlacement.MONUMENT_LIST.bannerAdUnitId(),
        onDismissClick = { onAdAction(AdAction.RequestRemoveAds) },
    )

    val currentOnAdAction by rememberUpdatedState(onAdAction)
    DisposableEffect(ordinal, activeAdId) {
        onDispose {
            activeAdId?.let { adId ->
                currentOnAdAction(
                    AdAction.Release(
                        placement = AdPlacement.MONUMENT_LIST,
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
        item(key = "monument-type-all", contentType = "type_chip") {
            FilterChip(
                selected = selected == null,
                onClick = { onSelectedChange(null) },
                label = { Text(stringResource(SharedRes.strings.all.resourceId)) }
            )
        }
        items(
            items = MonumentType.entries,
            key = { it.name },
            contentType = { "type_chip" }
        ) { type ->
            FilterChip(
                selected = selected == type,
                onClick = { onSelectedChange(type) },
                label = { Text(type.displayName(sp)) }
            )
        }
    }
}
