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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.GetConsoleTabsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.StringProvider

/**
 * The Rust Console list. Search runs on submit, as on the PC list; every filter
 * change rebuilds the pager from page 0.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ConsoleServerViewModel(
    getPagedConsoleServers: GetPagedConsoleServersUseCase,
    getConsoleTabs: GetConsoleTabsUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val analytics: AppAnalytics,
    private val consoleFollowCoordinator: ConsoleFollowCoordinator,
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

    val paging: Flow<PagingData<ConsoleServer>> = _state
        .map { it.query }
        .distinctUntilChanged()
        .flatMapLatest { getPagedConsoleServers(it) }
        .cachedIn(coroutineScope)

    /** Filters as the sheet opened, so closing it logs only a real change. */
    private var sheetBaseline: Int? = null
    private val toggleJobs = mutableMapOf<String, Job>()

    init {
        // Asked once: a failure just leaves the extra segment hidden, as before it existed.
        coroutineScope.launch {
            val tabs = getConsoleTabs().first()
            if (tabs is Result.Success) _state.update { it.copy(wipingSoonAvailable = tabs.data.wipingSoon) }
        }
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
                if (name != null) analytics.log(AnalyticsEvent.SearchPerformed(SEARCH_FEATURE))
            }
            ConsoleServerAction.OnClearSearch ->
                _state.update { it.copy(query = it.query.copy(name = null)) }
            is ConsoleServerAction.OnFilterChange ->
                _state.update { it.copy(query = action.query.copy(name = it.query.name)) }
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
        }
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
    }
}
