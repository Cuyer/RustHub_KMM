package pl.cuyer.rusthub.presentation.features.console

import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.CONFLATED
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleOrder
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.usecase.DeleteConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleTabsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import pl.cuyer.rusthub.domain.usecase.SaveConsoleSearchQueryUseCase
import pl.cuyer.rusthub.error_deleting_queries
import pl.cuyer.rusthub.error_deleting_query
import pl.cuyer.rusthub.error_fetching_search_history
import pl.cuyer.rusthub.error_fetching_servers
import pl.cuyer.rusthub.error_saving_search
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.presentation.model.toUi
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * The Rust Console list, kept in step with the PC list: search runs on submit and is kept in
 * the recent-search history, every filter change rebuilds the pager from page 0 and opens it at
 * the top, and pull to refresh forces a sync of the current query.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerViewModel(
    getPagedConsoleServers: GetPagedConsoleServersUseCase,
    getConsoleTabs: GetConsoleTabsUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
    private val consoleFollowCoordinator: ConsoleFollowCoordinator,
    private val consoleQuerySyncCoordinator: ConsoleQuerySyncCoordinator,
    connectivityObserver: ConnectivityObserver,
    getConsoleSearchQueries: GetConsoleSearchQueriesUseCase,
    private val saveConsoleSearchQuery: SaveConsoleSearchQueryUseCase,
    private val deleteConsoleSearchQueries: DeleteConsoleSearchQueriesUseCase,
) : BaseViewModel() {
    private val _state = MutableStateFlow(ConsoleServerState())
    val state: StateFlow<ConsoleServerState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    /**
     * One-shot reloads of the paged list: only after a follow change while Favourites is
     * shown, where the row must appear or go. In All the hearts already reflect the change,
     * and a reload would throw the user back to the top of a long list.
     */
    private val _listRefresh = Channel<Unit>(CONFLATED)
    val listRefresh: Flow<Unit> = _listRefresh.receiveAsFlow()

    /**
     * Bumped by a successful pull-to-refresh, which builds a new Pager for the same query.
     * The pull writes page 0 into the cache outside the Pager. A Pager that had scrolled to
     * the end keeps "end reached" until a refresh of its own writes the cache, so it would
     * drop its request for page 1 and stop at the first page; refreshing it does not help,
     * because its refresh finds the cache fresh and writes nothing. A new Pager starts
     * without the flag.
     */
    private val pagerGeneration = MutableStateFlow(0)

    val paging: Flow<PagingData<ConsoleServer>> = combine(
        _state.map { it.query }.distinctUntilChanged(),
        pagerGeneration,
    ) { query, _ -> query }
        .flatMapLatest { getPagedConsoleServers(it) }
        .cachedIn(coroutineScope)

    /** Filters as the sheet opened, so closing it logs only a real change. */
    private var sheetBaseline: Int? = null
    private val toggleJobs = mutableMapOf<String, Job>()

    init {
        // The stored answer, then the backend's; a failed request leaves the stored one.
        coroutineScope.launch {
            getConsoleTabs().collect { tabs ->
                _state.update { state ->
                    state.copy(
                        wipingSoonAvailable = tabs.wipingSoon,
                        recommendedAvailable = tabs.recommended,
                        query = if (!tabs.recommended && state.query.order == ConsoleOrder.RECOMMENDED) {
                            state.query.copy(order = ConsoleOrder.DEFAULT)
                        } else {
                            state.query
                        },
                    )
                }
            }
        }
        connectivityObserver.isConnected
            .onEach { connected -> _state.update { it.copy(isConnected = connected) } }
            .launchIn(coroutineScope)
        getConsoleSearchQueries()
            .map { queries -> queries.map { it.toUi() }.toImmutableList() }
            .distinctUntilChanged()
            .onEach { queries -> _state.update { it.copy(searchQueries = queries) } }
            .catchAndLog { sendMessage(stringProvider.get(SharedRes.strings.error_fetching_search_history)) }
            .launchIn(coroutineScope)
        observeResultCount()
        // A new query opens its results at the top, as on PC.
        _state.map { it.query }
            .distinctUntilChanged()
            .drop(1)
            .onEach { _state.update { it.copy(scrollToIndex = 0) } }
            .launchIn(coroutineScope)
        // Follows committed on the details screen; a row mid-request keeps its own state.
        coroutineScope.launch {
            consoleFollowCoordinator.follows.collect { committed ->
                _state.update { state ->
                    state.copy(
                        followOverrides = state.followOverrides +
                            committed.filterKeys { it !in state.followsInProgress },
                    )
                }
            }
        }
    }

    fun onAction(action: ConsoleServerAction) {
        when (action) {
            is ConsoleServerAction.OnSearch -> {
                val name = action.query.trim().takeIf { it.isNotEmpty() }
                _state.update { it.copy(query = it.query.copy(name = name)) }
                if (name != null) {
                    analytics.log(AnalyticsEvent.SearchPerformed(SEARCH_FEATURE))
                    saveSearch(name)
                }
            }
            ConsoleServerAction.OnClearSearch ->
                _state.update { it.copy(query = it.query.copy(name = null)) }
            is ConsoleServerAction.OnFilterChange -> _state.update { state ->
                val requested = action.query.copy(name = state.query.name)
                state.copy(
                    query = if (state.recommendedAvailable) {
                        requested
                    } else {
                        requested.copy(order = ConsoleOrder.DEFAULT)
                    },
                )
            }
            ConsoleServerAction.OnOpenFilters -> {
                sheetBaseline = _state.value.query.hashCode()
                _state.update { it.copy(isFilterSheetOpen = true) }
            }
            ConsoleServerAction.OnDismissFilters -> {
                val current = _state.value
                if (sheetBaseline != null && sheetBaseline != current.query.hashCode()) {
                    analytics.log(AnalyticsEvent.FilterApplied(current.activeFiltersCount))
                }
                sheetBaseline = null
                _state.update { it.copy(isFilterSheetOpen = false) }
            }
            is ConsoleServerAction.OnServerClick -> coroutineScope.launch {
                _uiEvent.send(UiEvent.Navigate(ConsoleServerDetails(action.server.hashId, action.server.name)))
            }
            is ConsoleServerAction.OnTabChange -> _state.update {
                it.copy(query = it.query.copy(tab = action.tab))
            }
            is ConsoleServerAction.OnToggleFollow -> toggleFollow(action.server)
            ConsoleServerAction.OnAcceptWipeAlertPrompt -> acceptWipeAlertPrompt()
            ConsoleServerAction.OnDismissWipeAlertPrompt -> dismissWipeAlertPrompt()
            ConsoleServerAction.OnRefresh -> refresh()
            is ConsoleServerAction.OnError -> coroutineScope.launch {
                sendMessage(
                    action.exception.toUserMessage(stringProvider)
                        ?: stringProvider.get(SharedRes.strings.error_unknown),
                )
            }
            ConsoleServerAction.DeleteSearchQueries -> deleteSearchQueries(query = null)
            is ConsoleServerAction.DeleteSearchQueryByQuery -> deleteSearchQueries(action.query)
            ConsoleServerAction.OnScrollConsumed -> _state.update { it.copy(scrollToIndex = null) }
        }
    }

    /** Forces a sync of the current query; the list keeps its cached rows until the new ones land. */
    private fun refresh() {
        if (_state.value.isRefreshing) return
        _state.update { it.copy(isRefreshing = true) }
        coroutineScope.launch {
            try {
                consoleQuerySyncCoordinator.refresh(_state.value.query, force = true)
                pagerGeneration.update { it + 1 }
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                sendMessage(
                    e.toUserMessage(stringProvider)
                        ?: stringProvider.get(SharedRes.strings.error_fetching_servers),
                )
            } finally {
                _state.update { it.copy(isRefreshing = false) }
            }
        }
    }

    private fun saveSearch(name: String) {
        coroutineScope.launch {
            try {
                saveConsoleSearchQuery(SearchQuery(id = null, query = name, timestamp = Clock.System.now()))
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                sendMessage(stringProvider.get(SharedRes.strings.error_saving_search))
            }
        }
    }

    private fun deleteSearchQueries(query: String?) {
        coroutineScope.launch {
            try {
                if (query != null) deleteConsoleSearchQueries(query) else deleteConsoleSearchQueries()
            } catch (e: Exception) {
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                sendMessage(
                    stringProvider.get(
                        if (query != null) {
                            SharedRes.strings.error_deleting_query
                        } else {
                            SharedRes.strings.error_deleting_queries
                        },
                    ),
                )
            }
        }
    }

    /**
     * The backend's match count for the current query, for the filter sheet's apply button.
     * A filter change swaps the cache key, and the new key reads as unknown until its first
     * page lands; holding a null briefly keeps the button's label from flickering, as on PC.
     */
    private fun observeResultCount() {
        _state.map { it.query.toCacheKey() }
            .distinctUntilChanged()
            .flatMapLatest { consoleQuerySyncCoordinator.observeResultCount(it) }
            .transformLatest { count ->
                if (count == null) delay(RESULT_COUNT_UNKNOWN_GRACE_MS.milliseconds)
                emit(count)
            }
            .distinctUntilChanged()
            .onEach { count -> _state.update { it.copy(resultCount = count) } }
            .launchIn(coroutineScope)
    }

    private suspend fun sendMessage(message: String) {
        snackbarController.sendEvent(SnackbarEvent(message = message, duration = Duration.SHORT))
    }

    private fun toggleFollow(server: ConsoleServer) {
        if (server.hashId in _state.value.followsInProgress) return
        val current = _state.value
        val previousOverride = current.followOverrides[server.hashId]
        val isFollowing = previousOverride ?: server.isFavorite
        _state.update {
            it.copy(
                followOverrides = it.followOverrides + (server.hashId to !isFollowing),
                followsInProgress = it.followsInProgress + server.hashId,
            )
        }
        toggleJobs[server.hashId] = coroutineScope.launch {
            val outcome = consoleFollowCoordinator.toggleFollow(
                ConsoleFollowRequest(
                    hashId = server.hashId,
                    serverName = server.name,
                    isFollowing = isFollowing,
                ),
            )
            _state.update {
                it.copy(
                    followOverrides = if (outcome.changed) {
                        it.followOverrides + (server.hashId to !isFollowing)
                    } else if (previousOverride == null) {
                        it.followOverrides - server.hashId
                    } else {
                        it.followOverrides + (server.hashId to previousOverride)
                    },
                    followsInProgress = it.followsInProgress - server.hashId,
                    wipeAlertPrompt = outcome.wipeAlertPrompt,
                )
            }
            if (outcome.changed && _state.value.query.tab == ConsoleListTab.FAVOURITES) _listRefresh.trySend(Unit)
            if (outcome.limitReached) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.favourite_limit_reached),
                        duration = Duration.SHORT,
                    ),
                )
            }
            toggleJobs -= server.hashId
        }
    }

    private fun acceptWipeAlertPrompt() {
        val prompt = _state.value.wipeAlertPrompt ?: return
        _state.update { it.copy(wipeAlertPrompt = null) }
        coroutineScope.launch { consoleFollowCoordinator.acceptWipeAlertPrompt(prompt) }
    }

    private fun dismissWipeAlertPrompt() {
        _state.update { it.copy(wipeAlertPrompt = null) }
        coroutineScope.launch { consoleFollowCoordinator.dismissWipeAlertPrompt() }
    }

    private companion object {
        const val SEARCH_FEATURE = "console_servers"
        const val RESULT_COUNT_UNKNOWN_GRACE_MS = 300L
    }
}
