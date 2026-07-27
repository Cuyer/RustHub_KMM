package pl.cuyer.rusthub.presentation.features.monument

import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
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
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.MonumentType
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.usecase.DeleteMonumentSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetMonumentSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedMonumentsUseCase
import pl.cuyer.rusthub.domain.usecase.SaveMonumentSearchQueryUseCase
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.toUi
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.MonumentsScheduler
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class MonumentViewModel(
    private val getPagedMonumentsUseCase: GetPagedMonumentsUseCase,
    private val monumentSyncDataSource: MonumentSyncDataSource,
    private val monumentsScheduler: MonumentsScheduler,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
    private val saveSearchQueryUseCase: SaveMonumentSearchQueryUseCase,
    private val getSearchQueriesUseCase: GetMonumentSearchQueriesUseCase,
    private val deleteSearchQueriesUseCase: DeleteMonumentSearchQueriesUseCase,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(MonumentState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value,
    )

    private val query = state
        .map { it.query }
        .distinctUntilChanged()

    private val typeFlow = state
        .map { it.selectedType }
        .distinctUntilChanged()

    // Trigger paging refresh when monument sync state changes so that UI shows
    // loading/shimmer state and paging sources are recreated after a language
    // change / sync event.
    private val syncStateFlow = state
        .map { it.syncState }
        .distinctUntilChanged()

    init {
        observeSyncState()
        observeSearchQueries()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val paging: Flow<PagingData<Monument>> =
        // include syncStateFlow in the combine so that when sync state (e.g. PENDING)
        // changes we re-create the paging flow and re-query monuments using the
        // current app language.
        combine(query, typeFlow, syncStateFlow) { query, type, _ ->
            Pair(query, type)
        }
            .flatMapLatest { (query, type) ->
                getPagedMonumentsUseCase(query, type, getCurrentAppLanguage())
            }
            .cachedIn(coroutineScope)
            .catchAndLog { }

    fun onAction(action: MonumentAction) {
        when (action) {
            is MonumentAction.OnMonumentClick -> navigateToMonument(action.slug)
            is MonumentAction.OnSearch -> handleSearch(action.query)
            is MonumentAction.OnTypeChange -> changeType(action.type)
            MonumentAction.OnRefresh -> refreshMonuments()
            MonumentAction.OnClearSearchQuery -> clearSearchQuery()
            MonumentAction.DeleteSearchQueries -> deleteSearchQueries(null)
            is MonumentAction.DeleteSearchQueryByQuery -> deleteSearchQueries(action.query)
            is MonumentAction.OnError -> sendSnackbarEvent(
                action.exception.toUserMessage(stringProvider)
                    ?: stringProvider.get(SharedRes.strings.error_unknown)
            )
            MonumentAction.OnScrollConsumed -> _state.update { it.copy(scrollToIndex = null) }
        }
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
            sendSnackbarEvent(stringProvider.get(SharedRes.strings.monument_query_cannot_be_empty))
        }
    }

    private fun changeType(type: MonumentType?) {
        if (_state.value.selectedType == type) return
        _state.update { it.copy(selectedType = type) }
        scrollToTop()
    }

    private fun clearSearchQuery() {
        if (_state.value.query.isEmpty()) return
        _state.update { it.copy(query = "") }
        scrollToTop()
    }

    private fun deleteSearchQueries(query: String?) {
        coroutineScope.launch {
            runCatching {
                if (query != null) deleteSearchQueriesUseCase(query)
                else deleteSearchQueriesUseCase()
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

    private fun observeSearchQueries() {
        getSearchQueriesUseCase()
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

    private fun updateSearchQueries(mappedQueries: ImmutableList<SearchQueryUi>) {
        _state.update { state ->
            if (state.searchQueries == mappedQueries) {
                state
            } else {
                state.copy(searchQueries = mappedQueries)
            }
        }
    }

    private fun navigateToMonument(slug: String) {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(MonumentDetails(slug)))
        }
    }

    private fun observeSyncState() {
        coroutineScope.launch {
            monumentSyncDataSource.observeState().collect { stateValue ->
                stateValue ?: return@collect
                _state.update { current ->
                    val isRefreshing = if (stateValue == MonumentSyncState.DONE) {
                        false
                    } else {
                        current.isRefreshing
                    }
                    if (current.syncState == stateValue && current.isRefreshing == isRefreshing) {
                        current
                    } else {
                        current.copy(syncState = stateValue, isRefreshing = isRefreshing)
                    }
                }
            }
        }
    }

    private fun refreshMonuments() {
        coroutineScope.launch {
            if (_state.value.isRefreshing) return@launch
            _state.update { it.copy(isRefreshing = true) }
            runCatching {
                monumentSyncDataSource.setState(MonumentSyncState.PENDING)
                monumentsScheduler.startNow()
            }.onFailure { throwable ->
                throwable.rethrowIfCancellation()
                _state.update { it.copy(isRefreshing = false) }
                sendSnackbarEvent(
                    throwable.toUserMessage(stringProvider)
                        ?: stringProvider.get(SharedRes.strings.error_unknown)
                )
            }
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
        const val SEARCH_FEATURE = "monuments"
    }
}
