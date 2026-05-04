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
import com.skydoves.compose.stability.runtime.TraceRecomposition
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import pl.cuyer.rusthub.android.testing.TestTags
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.ads.NativeAdCard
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
import androidx.compose.runtime.rememberUpdatedState
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.InlineFeedAdUiState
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
    val searchQueryUi by remember(state) { derivedStateOf { state.value.searchQueries } }
    val selectedType by remember(state) { derivedStateOf { state.value.selectedType } }
    val syncState by remember(state) { derivedStateOf { state.value.syncState } }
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
    val itemCount = pagedList.itemCount
    val refreshNotLoading = pagedList.loadState.refresh is LoadState.NotLoading

    LaunchedEffect(itemCount, refreshNotLoading) {
        onAdAction(
            AdAction.OnInlineFeedSnapshot(
                placement = AdPlacement.MONUMENT_LIST,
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
                modifier = topBarModifier,
                textFieldState = textFieldState,
                searchQueryUi = searchQueryUi,
                selectedType = selectedType,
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
            syncState = syncState,
            inlineAdState = inlineAdStateState,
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
    pagedList: LazyPagingItems<Monument>,
    lazyListState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    syncState: MonumentSyncState,
    inlineAdState: State<InlineFeedAdUiState>,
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
            // See ServerScreen — tag the wrapper, not the inner LazyColumn,
            // so the anchor is present across all four content states.
            .testTag(TestTags.MONUMENT_LIST)
    ) {
        if (syncState == MonumentSyncState.PENDING) {
            MonumentPendingSyncContent()
        } else {
            val loadState = pagedList.loadState
            val refreshError = (loadState.refresh as? LoadState.Error)?.error
            LaunchedEffect(refreshError) {
                refreshError?.let(onError)
            }
            val contentState = resolveMonumentListContentState(
                itemCount = pagedList.itemCount,
                refresh = loadState.refresh,
                append = loadState.append,
            )
            AnimatedContent(
                targetState = contentState,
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
                        MonumentPagedListContent(
                            pagedList = pagedList,
                            lazyListState = lazyListState,
                            inlineAdState = inlineAdState,
                            onAdAction = onAdAction,
                            onMonumentClick = onMonumentClick
                        )
                    }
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

private fun resolveMonumentListContentState(
    itemCount: Int,
    refresh: LoadState,
    append: LoadState,
): MonumentListContentState {
    return when {
        itemCount == 0 && refresh is LoadState.Loading -> MonumentListContentState.Loading
        itemCount == 0 && refresh is LoadState.Error -> MonumentListContentState.Error
        itemCount == 0 &&
            refresh is LoadState.NotLoading &&
            append.endOfPaginationReached -> MonumentListContentState.Empty
        itemCount == 0 -> MonumentListContentState.Loading
        else -> MonumentListContentState.Content
    }
}

@Composable
private fun MonumentPendingSyncContent() {
    // No `testTag` — wrapper PullToRefreshBox in MonumentScreenContent owns it.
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
    inlineAdState: State<InlineFeedAdUiState>,
    onAdAction: (AdAction) -> Unit,
    onMonumentClick: (String) -> Unit
) {
    // Observe only layout-affecting parts of ad state here.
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

    fun peekOrganicItem(displayIndex: Int): Monument? {
        val itemIndex = organicItemIndex(displayIndex)
        if (itemIndex !in 0 until pagedList.itemCount) {
            return null
        }
        return pagedList.peek(itemIndex)
    }

    LazyColumn(
        // No `testTag` — wrapper PullToRefreshBox in MonumentScreenContent owns it.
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
                    "monument-inline-ad-${adOrdinal(displayIndex)}"
                } else {
                    val itemIndex = organicItemIndex(displayIndex)
                    peekOrganicItem(displayIndex)?.let { monument ->
                        monument.slug ?: "${monument.name.orEmpty()}|${monument.iconUrl.orEmpty()}"
                    } ?: "monument-placeholder-$itemIndex"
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
                // Pass the State wrapper and ordinal; the row will read its own slot.
                MonumentInlineAdItem(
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
            val monument = pagedList[itemIndex] ?: return@items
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

@TraceRecomposition("MonumentInlineAdItem")
@Composable
private fun MonumentInlineAdItem(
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
