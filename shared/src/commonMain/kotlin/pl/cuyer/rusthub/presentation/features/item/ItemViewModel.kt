package pl.cuyer.rusthub.presentation.features.item

import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.error_deleting_queries
import pl.cuyer.rusthub.error_deleting_query
import pl.cuyer.rusthub.error_fetching_search_history
import pl.cuyer.rusthub.error_saving_search
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.item_query_cannot_be_empty
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.data.sync.item.ItemCatalogRefreshCoordinator
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.DeleteItemSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetItemSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedItemsUseCase
import pl.cuyer.rusthub.domain.usecase.SaveItemSearchQueryUseCase
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.toUi
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class ItemViewModel(
    private val getPagedItemsUseCase: GetPagedItemsUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
    private val saveSearchQueryUseCase: SaveItemSearchQueryUseCase,
    private val getSearchQueriesUseCase: GetItemSearchQueriesUseCase,
    private val deleteSearchQueriesUseCase: DeleteItemSearchQueriesUseCase,
    private val connectivityObserver: ConnectivityObserver,
    private val catalogRefreshCoordinator: ItemCatalogRefreshCoordinator,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ItemState(language = getCurrentAppLanguage()))
    val state = _state
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = _state.value
        )

    private val query = state
        .map { it.query }
        .distinctUntilChanged()

    private val categoryFlow = state
        .map { it.selectedCategory }
        .distinctUntilChanged()

    private val languageFlow = state
        .map { it.language }
        .distinctUntilChanged()

    private var searchQueriesJob: Job? = null
    private var connectivityJob: Job? = null

    init {
        observeSearchQueries()
        observeConnectivity()
        observeCatalogRefresh()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val paging: Flow<PagingData<ItemSummary>> =
        combine(query, categoryFlow, languageFlow) { query, category, language ->
            Triple(query, category, language)
        }.flatMapLatest { (query, category, language) ->
            getPagedItemsUseCase(query, category, language)
        }
            .cachedIn(coroutineScope)
            .catchAndLog { }

    fun onAction(action: ItemAction) {
        when (action) {
            is ItemAction.OnItemClick -> navigateToItem(action.id, action.name, action.image)
            is ItemAction.OnSearch -> handleSearch(action.query)
            is ItemAction.OnCategoryChange -> changeCategory(action.category)
            is ItemAction.OnLanguageChange -> changeLanguage(action.language)
            ItemAction.OnRefresh -> refreshItems()
            is ItemAction.OnRefreshSettled -> onRefreshSettled(action.error)
            ItemAction.OnClearSearchQuery -> clearSearchQuery()
            ItemAction.DeleteSearchQueries -> deleteSearchQueries(null)
            is ItemAction.DeleteSearchQueryByQuery -> deleteSearchQueries(action.query)
            is ItemAction.OnError -> sendSnackbarEvent(
                action.exception.toUserMessage(stringProvider) ?: stringProvider.get(
                    SharedRes.strings.error_unknown
                )
            )
            ItemAction.OnScrollConsumed -> _state.update { it.copy(scrollToIndex = null) }
        }
    }

    private fun refreshItems() {
        if (_state.value.isRefreshing) return
        // The paging pipeline owns the actual network work: bumping the tick
        // makes the screen call refresh() on its LazyPagingItems, which drives
        // the RemoteMediator to re-fetch page 1 for the active query.
        _state.update { it.copy(isRefreshing = true, refreshTick = it.refreshTick + 1) }
    }

    private fun onRefreshSettled(error: Throwable?) {
        _state.update { it.copy(isRefreshing = false) }
        error?.let {
            sendSnackbarEvent(
                it.toUserMessage(stringProvider)
                    ?: stringProvider.get(SharedRes.strings.error_unknown)
            )
            return
        }
        // The refresh restarted the list's pagination at page 2; the catalog completes it again.
        coroutineScope.launch { catalogRefreshCoordinator.refreshIfStale(_state.value.language) }
    }

    private fun changeLanguage(language: Language) {
        if (_state.value.language == language) return
        _state.update { it.copy(language = language) }
        scrollToTop()
    }

    private fun changeCategory(category: ItemCategory?) {
        if (_state.value.selectedCategory == category) return
        _state.update { currentState ->
            currentState.copy(
                selectedCategory = category
            )
        }
        scrollToTop()
    }

    private fun navigateToItem(id: Long, name: String, image: String?) {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(ItemDetails(id, name, image)))
        }
    }

    private fun observeSearchQueries() {
        searchQueriesJob?.cancel()

        searchQueriesJob = getSearchQueriesUseCase()
            .distinctUntilChanged()
            .map { queries -> queries.map { it.toUi() }.toImmutableList() }
            .flowOn(Dispatchers.Default)
            .onEach { mappedQueries ->
                updateSearchQueries(mappedQueries)
            }
            .catchAndLog {
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_fetching_search_history))
            }
            .launchIn(coroutineScope)
    }

    private fun handleSearch(query: String) {
        if (query.isNotEmpty()) {
            analytics.log(AnalyticsEvent.SearchPerformed(SEARCH_FEATURE))
            coroutineScope.launch {
                runCatching {
                    saveSearchQueryUseCase(
                        SearchQuery(query = query, timestamp = Clock.System.now(), id = null)
                    )
                }.onFailure {
                    it.rethrowIfCancellation()
                    sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_saving_search))
                }.onSuccess {
                    val shouldScroll = _state.value.query != query
                    _state.update { current ->
                        if (current.query == query) current else current.copy(query = query)
                    }
                    if (shouldScroll) scrollToTop()
                }
            }
        } else {
            sendSnackbarEvent(stringProvider.get(SharedRes.strings.item_query_cannot_be_empty))
        }
    }

    private fun deleteSearchQueries(query: String?) {
        coroutineScope.launch {
            runCatching {
                if (query != null) deleteSearchQueriesUseCase(query) else deleteSearchQueriesUseCase()
            }.onFailure {
                it.rethrowIfCancellation()
                val msg = if (query != null) {
                    stringProvider.get(SharedRes.strings.error_deleting_query)
                } else {
                    stringProvider.get(SharedRes.strings.error_deleting_queries)
                }
                sendSnackbarEvent(msg)
            }
        }
    }

    private fun clearSearchQuery() {
        if (_state.value.query.isEmpty()) return
        _state.update { it.copy(query = "") }
        scrollToTop()
    }

    private fun updateSearchQueries(mappedQueries: ImmutableList<SearchQueryUi>) {
        _state.update { state ->
            if (state.searchQueries == mappedQueries) {
                state
            } else {
                state.copy(searchQueries = mappedQueries)
            }
        }
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                _state.update { state ->
                    if (state.isConnected == connected) {
                        state
                    } else {
                        state.copy(isConnected = connected)
                    }
                }
            }
            .launchIn(coroutineScope)
    }

    /** Keeps the whole catalog cached for offline use: on arrival, online again, new language. */
    private fun observeCatalogRefresh() {
        coroutineScope.launch {
            combine(languageFlow, connectivityObserver.isConnected) { language, connected ->
                language.takeIf { connected }
            }
                .filterNotNull()
                .collectLatest { catalogRefreshCoordinator.refreshIfStale(it) }
        }
    }

    private fun scrollToTop() {
        _state.update { it.copy(scrollToIndex = 0) }
    }

    private fun sendSnackbarEvent(
        message: String,
        actionText: String? = null,
        action: () -> Unit = {},
        duration: Duration? = null
    ) {
        coroutineScope.launch {
            snackbarController.sendEvent(
                event = SnackbarEvent(
                    message = message,
                    action = actionText?.let { SnackbarAction(name = it, action = action) },
                    duration = duration ?: Duration.SHORT
                )
            )
        }
    }

    private companion object {
        const val SEARCH_FEATURE = "items"
    }
}
