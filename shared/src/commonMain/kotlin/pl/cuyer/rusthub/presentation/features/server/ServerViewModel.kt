package pl.cuyer.rusthub.presentation.features.server

import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.add_widget
import pl.cuyer.rusthub.anonymous_favourite_limit_reached
import pl.cuyer.rusthub.anonymous_notification_limit_reached
import pl.cuyer.rusthub.days_short
import pl.cuyer.rusthub.email_not_confirmed
import pl.cuyer.rusthub.error_clearing_filters
import pl.cuyer.rusthub.error_deleting_queries
import pl.cuyer.rusthub.error_deleting_query
import pl.cuyer.rusthub.error_fetching_filters
import pl.cuyer.rusthub.error_fetching_search_history
import pl.cuyer.rusthub.error_fetching_servers
import pl.cuyer.rusthub.error_saving_filters
import pl.cuyer.rusthub.error_saving_search
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.following_alerts_off
import pl.cuyer.rusthub.force_wipe_reminder_off
import pl.cuyer.rusthub.force_wipe_reminder_on
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.minutes_short
import pl.cuyer.rusthub.no_ip_available
import pl.cuyer.rusthub.notification_limit_reached
import pl.cuyer.rusthub.notifications_blocked_open_settings
import pl.cuyer.rusthub.resend
import pl.cuyer.rusthub.saved_to_clipboard
import pl.cuyer.rusthub.server_address
import pl.cuyer.rusthub.server_query_cannot_be_empty
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.turn_on
import pl.cuyer.rusthub.widget_offer
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.CountryRegionMapper
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.ForceWipe
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerListLocalizedStrings
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.model.asRequestedFor
import pl.cuyer.rusthub.domain.model.toCacheKey
import pl.cuyer.rusthub.domain.model.toServerListItemUi
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncCoordinator
import pl.cuyer.rusthub.domain.usecase.ClearFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.EnsureDefaultFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersOptionsUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedServersUseCase
import pl.cuyer.rusthub.domain.usecase.GetSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.SaveFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.SaveSearchQueryUseCase
import pl.cuyer.rusthub.presentation.model.DEFAULT_SORT
import pl.cuyer.rusthub.presentation.model.FilterSortOption
import pl.cuyer.rusthub.presentation.model.FilterUi
import pl.cuyer.rusthub.presentation.model.RANGE_RANKING
import pl.cuyer.rusthub.presentation.model.SearchQueryUi
import pl.cuyer.rusthub.presentation.model.ServerListItemUi
import pl.cuyer.rusthub.presentation.model.activeFiltersCount
import pl.cuyer.rusthub.presentation.model.orDefaultSort
import pl.cuyer.rusthub.presentation.model.toDomain
import pl.cuyer.rusthub.presentation.model.toSortSelection
import pl.cuyer.rusthub.presentation.model.toUi
import pl.cuyer.rusthub.presentation.model.toggled
import pl.cuyer.rusthub.presentation.model.wipingSoonActive
import pl.cuyer.rusthub.presentation.model.withCheckbox
import pl.cuyer.rusthub.presentation.model.withDerivedUi
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.formatLocalDateTime
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.Clock.System
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.Duration as TimeDuration

private const val FILTER_SAVE_DEBOUNCE_MS = 150L
private const val RESULT_COUNT_UNKNOWN_GRACE_MS = 300L
/** A short snackbar shows for four seconds; the widget offer follows one. */
internal const val WIDGET_OFFER_AFTER_CONFIRMATION_MS = 4_500L

@OptIn(ExperimentalTime::class)
class ServerViewModel(
    private val clipboardHandler: ClipboardHandler,
    private val snackbarController: SnackbarController,
    getPagedServersUseCase: GetPagedServersUseCase,
    private val serverQuerySyncCoordinator: ServerQuerySyncCoordinator,
    private val getFiltersUseCase: GetFiltersUseCase,
    private val getFiltersOptions: GetFiltersOptionsUseCase,
    private val saveFiltersUseCase: SaveFiltersUseCase,
    private val clearFiltersUseCase: ClearFiltersUseCase,
    private val analytics: AppAnalytics,
    private val saveSearchQueryUseCase: SaveSearchQueryUseCase,
    private val getSearchQueriesUseCase: GetSearchQueriesUseCase,
    private val deleteSearchQueriesUseCase: DeleteSearchQueriesUseCase,
    private val ensureDefaultFiltersUseCase: EnsureDefaultFiltersUseCase,
    private val stringProvider: StringProvider,
    private val getUserUseCase: GetUserUseCase,
    private val followServerCoordinator: FollowServerCoordinator,
    private val forceWipeReminderCoordinator: ForceWipeReminderCoordinator,
    private val connectivityObserver: ConnectivityObserver,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ServerState(language = getCurrentAppLanguage()))
    val state = _state
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = _state.value
        )

    private val queryFlow = state
        .map { it.query }
        .distinctUntilChanged()

    private val filtersFlow = getFiltersUseCase()
        .distinctUntilChanged()

    private val languageFlow = state
        .map { it.language }
        .distinctUntilChanged()

    // Declared ahead of `init`: property initializers run in declaration order, so
    // leaving these below the init block reset every job handle assigned there back
    // to null and the `?.cancel()` guards silently stopped working.
    private var forceWipeJob: Job? = null
    private var filtersJob: Job? = null
    private var searchQueriesJob: Job? = null
    private var connectivityJob: Job? = null
    private var sessionJob: Job? = null
    private var filterSaveJob: Job? = null
    private var resultCountJob: Job? = null
    private var forceWipeReminderJob: Job? = null
    private var wipeAlertPromptJob: Job? = null

    /**
     * Servers whose follow toggle is still in flight.
     *
     * Per id rather than one job handle: rows are independent, and cancelling
     * one row's toggle because another was tapped could leave the bookmark
     * stored without its alert. A second tap on the same row is ignored instead
     * of cancelling the first, for the same reason.
     */
    private val followsInFlight = mutableSetOf<Long>()

    /** Mirrors the signed-in user, for the confirmation gate and limit copy. */
    private var currentUser: User? = null
    private var emailConfirmed: Boolean = true

    /**
     * The filters as they stood when the filter sheet opened, with the sort and
     * the tab left out; null while the sheet is closed. See [closeFilterSheet].
     */
    private var filterSheetBaseline: ServerQuery? = null

    init {
        observeSession()
        observeSearchQueries()
        observeConnectivity()
        observeResultCount()
        observeForceWipe()
        observeForceWipeReminder()
        coroutineScope.launch {
            ensureDefaultFiltersUseCase()
        }
    }

    /**
     * The bell's state is the preference AND the permission. The preference
     * is observed; the permission is sampled on every change and again on
     * resume, because system settings can revoke it while the app is away.
     */
    private fun observeForceWipeReminder() {
        forceWipeReminderJob?.cancel()
        forceWipeReminderJob = forceWipeReminderCoordinator.preference
            .onEach { wanted ->
                val armed = wanted && forceWipeReminderCoordinator.isPermissionGranted()
                _state.update { it.copy(forceWipeReminderArmed = armed) }
            }
            .catchAndLog { }
            .launchIn(coroutineScope)
    }

    private fun refreshForceWipeReminder() {
        coroutineScope.launch {
            val armed = forceWipeReminderCoordinator.isArmed()
            _state.update { it.copy(forceWipeReminderArmed = armed) }
        }
    }

    /**
     * Ticks the force-wipe countdown once a minute.
     *
     * Aligned to the minute boundary so the displayed value changes when the
     * minute actually rolls over rather than drifting by however long the
     * screen has been open.
     */
    private fun observeForceWipe() {
        forceWipeJob?.cancel()
        forceWipeJob = coroutineScope.launch {
            while (isActive) {
                // One clock read for both the countdown and the date label:
                // taking `now` twice can straddle the release instant and show
                // "0m" against next month's date.
                val now = Clock.System.now()
                val remaining = ForceWipe.timeUntilNext(now)
                _state.update { it.copy(forceWipe = remaining.toForceWipeUi(now)) }
                delay(remaining.untilNextMinuteTick())
            }
        }
    }

    private fun TimeDuration.toForceWipeUi(now: Instant): ForceWipeUi {
        val days = inWholeDays
        val hours = inWholeHours % 24
        val minutes = inWholeMinutes % 60
        // One entry per unit, so the card can animate the unit that changed
        // and leave the others standing.
        val segments = buildList {
            if (days > 0) add("$days${stringProvider.get(SharedRes.strings.days_short)}")
            add("$hours${stringProvider.get(SharedRes.strings.hours_short)}")
            add("$minutes${stringProvider.get(SharedRes.strings.minutes_short)}")
        }
        val target = ForceWipe.nextAfter(now).toLocalDateTime(TimeZone.currentSystemDefault())
        return ForceWipeUi(
            countdown = segments.joinToString(" "),
            countdownSegments = segments.toImmutableList(),
            dateLabel = formatLocalDateTime(target),
            cycleProgress = ForceWipe.cycleProgress(now),
            isImminent = inWholeHours < IMMINENT_THRESHOLD_HOURS,
        )
    }

    /** Time to the next whole-minute boundary of the countdown. */
    private fun TimeDuration.untilNextMinuteTick(): TimeDuration {
        val remainder = this - inWholeMinutes.minutes
        // A remainder of a few nanoseconds would otherwise schedule a
        // near-instant wake-up and burn a couple of loop iterations.
        return if (remainder < 1.seconds) 1.minutes else remainder
    }

    private data class ServerFiltersUiState(
        val filters: FilterUi?,
        val selectedFilter: ServerFilter,
        val wipingSoonActive: Boolean,
        val activeFiltersCount: Int
    )

    private val pagerGeneration = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val paging: Flow<PagingData<ServerListItemUi>> =
        combine(
            queryFlow,
            filtersFlow,
            languageFlow,
            pagerGeneration,
        ) { query, filters, language, _ ->
            Triple(query, filters, language)
        }
            .flatMapLatest { (query, filters, _) ->
                filters?.let {
                    // Resolved once per emission rather than per row: constructing this
                    // inside the mapper would cost ~14 resource lookups per server on the
                    // scroll hot path, and pre-computing it once means the detail sort
                    // order is computed once too. Keying the flow on the language rebuilds
                    // it after a locale switch, so every row is relabelled instead of
                    // keeping the strings resolved when the ViewModel was created.
                    val listStrings = ServerListLocalizedStrings(stringProvider)
                    getPagedServersUseCase(
                        searchQuery = query,
                        filters = it.asRequestedFor(query)
                    ).map { pagingData ->
                        pagingData.map { it.toServerListItemUi(listStrings) }
                    }.flowOn(Dispatchers.Default)
                } ?: flowOf(PagingData.empty())
            }
            .cachedIn(coroutineScope)
            .catchAndLog {
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_fetching_servers))
            }

    private fun observeSearchQueries() {
        searchQueriesJob?.cancel()

        searchQueriesJob = getSearchQueriesUseCase()
            .distinctUntilChanged()
            .map { searchQuery ->
                searchQuery.map { it.toUi() }.toImmutableList()
            }
            .flowOn(Dispatchers.Default)
            .onEach { mappedQuery ->
                updateSearchQuery(mappedQuery)
            }
            .catchAndLog {
                sendSnackbarEvent(
                    stringProvider.get(SharedRes.strings.error_fetching_search_history)
                )
            }
            .launchIn(coroutineScope)
    }

    private fun observeSession() {
        sessionJob?.cancel()

        sessionJob = getUserUseCase()
            .onEach { user ->
                currentUser = user
                emailConfirmed = user?.emailConfirmed == true
            }
            .map { user -> user?.let { "${it.provider.name}:${it.username}" } }
            .distinctUntilChanged()
            .onEach { sessionKey ->
                if (sessionKey == null) {
                    updateFilters(filters = null)
                    updateIsLoadingFilters(true)
                } else {
                    refreshOptions()
                }
            }
            .launchIn(coroutineScope)
    }

    private fun updateSearchQuery(mappedQuery: ImmutableList<SearchQueryUi>) {
        _state.update { state ->
            if (state.searchQueries == mappedQuery) {
                state
            } else {
                state.copy(searchQueries = mappedQuery)
            }
        }
    }


    private fun observeFilters() {
        filtersJob?.cancel()

        updateIsLoadingFilters(true)
        filtersJob = combine(
            getFiltersOptions.invoke(),
            filtersFlow
        ) { filtersOptions, filters ->
            val areFiltersUnset = filters?.playerCount == null &&
                    filters?.groupLimit == null &&
                    filters?.ranking == null
            val effectiveFilters = if (areFiltersUnset) {
                filters?.copy(
                    playerCount = 0,
                    groupLimit = 0,
                    ranking = 0
                )
            } else {
                filters
            }

            if (filtersOptions == null || filtersOptions.maxPlayerCount == 0) {
                return@combine FilterUi(
                    filter = effectiveFilters?.filter ?: ServerFilter.ALL,
                    // Options stay empty (the sheet shows its empty state), but
                    // the selection must survive so the chip row still knows
                    // whether "Wiping soon" is in effect.
                    sort = FilterSortOption(
                        selected = effectiveFilters?.orders.toSortSelection(),
                    ),
                ).withDerivedUi()
            }

            effectiveFilters.toUi(
                stringProvider = stringProvider,
                maps = filtersOptions.maps.map { it.displayName },
                flags = filtersOptions.flags.map { it.displayName },
                regions = filtersOptions.regions.map { it.displayName(stringProvider) },
                difficulties = filtersOptions.difficulty.map { it.displayName },
                schedules = filtersOptions.wipeSchedules.map { it.displayName(stringProvider) },
                playerCount = filtersOptions.maxPlayerCount,
                groupLimit = filtersOptions.maxGroupLimit,
                ranking = filtersOptions.maxRanking
            )
        }
            .map { filters ->
                filters.toServerFiltersUiState()
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
            .onEach { mappedFiltersState ->
                updateFilters(mappedFiltersState)
                updateIsLoadingFilters(false)
            }
            .catchAndLog {
                updateIsLoadingFilters(false)
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_fetching_filters))
            }
            .launchIn(coroutineScope)
    }

    private fun FilterUi?.toServerFiltersUiState(): ServerFiltersUiState {
        val derived = this?.withDerivedUi()
        return ServerFiltersUiState(
            filters = derived,
            selectedFilter = derived?.filter ?: ServerFilter.ALL,
            wipingSoonActive = derived?.wipingSoonActive() ?: false,
            activeFiltersCount = derived?.activeFiltersCount() ?: 0
        )
    }

    private fun ServerState.copyWithFilters(filters: FilterUi?): ServerState {
        val derived = filters?.withDerivedUi()
        return copy(
            filters = derived,
            selectedFilter = derived?.filter ?: ServerFilter.ALL,
            wipingSoonActive = derived?.wipingSoonActive() ?: false,
            activeFiltersCount = derived?.activeFiltersCount() ?: 0
        )
    }

    private fun updateFilters(filtersState: ServerFiltersUiState) {
        _state.update {
            it.copy(
                filters = filtersState.filters,
                selectedFilter = filtersState.selectedFilter,
                wipingSoonActive = filtersState.wipingSoonActive,
                activeFiltersCount = filtersState.activeFiltersCount
            )
        }
    }

    private fun updateFilters(filters: FilterUi?) {
        updateFilters(filters.toServerFiltersUiState())
    }

    private fun refreshOptions() {
        filtersJob?.cancel()
        observeFilters()
    }

    fun onAction(action: ServerAction) {
        when (action) {
            is ServerAction.OnServerClick -> navigateToServer(action.id, action.name)
            is ServerAction.OnLongServerClick -> saveIpToClipboard(action.ipAddress)
            is ServerAction.OnToggleFollow -> toggleFollow(action)
            is ServerAction.OnSearch -> handleSearch(query = action.query)
            ServerAction.OnRefresh -> refreshServers()
            is ServerAction.OnClearFilters -> clearFilters()
            is ServerAction.OnClearSearchQuery -> clearSearchQuery()
            is ServerAction.DeleteSearchQueries -> deleteSearchQueries(null)
            is ServerAction.DeleteSearchQueryByQuery -> deleteSearchQueries(action.query)
            is ServerAction.OnError -> sendSnackbarEvent(
                action.exception.toUserMessage(stringProvider) ?: stringProvider.get(
                    SharedRes.strings.error_unknown
                )
            )

            is ServerAction.OnFilterChange -> updateFilter(action.filter)
            ServerAction.OnForceWipeReminderToggle -> toggleForceWipeReminder()
            ServerAction.OnAcceptWipeAlertPrompt -> acceptWipeAlertPrompt()
            ServerAction.OnDismissWipeAlertPrompt -> dismissWipeAlertPrompt()
            ServerAction.OnResume -> refreshForceWipeReminder()
            ServerAction.OnWipingSoonSelected -> selectWipingSoon()
            is ServerAction.OnSortToggle -> toggleSort(action.index)
            is ServerAction.OnLanguageChange -> changeLanguage(action.language)
            is ServerAction.OnDropdownChange -> updateDropdown(action.index, action.selectedIndex)
            is ServerAction.OnCheckboxChange -> updateCheckbox(action.index, action.isChecked)
            is ServerAction.OnRangeChange -> updateRange(action.index, action.value)
            is ServerAction.RefreshOptions -> refreshOptions()
            ServerAction.OnScrollConsumed -> _state.update { it.copy(scrollToIndex = null) }
            ServerAction.OnFilterSheetOpened -> openFilterSheet()
            ServerAction.OnFilterSheetClosed -> closeFilterSheet()
        }
    }

    /**
     * Re-resolves everything this ViewModel localized eagerly.
     *
     * A locale switch recreates the Activity but not this ViewModel, so the row
     * labels baked into the paged UI models, the filter sheet labels held in state
     * and the force-wipe countdown suffixes all stay in the previous language until
     * they are rebuilt. [languageFlow] drives the paging remap; the other two are
     * one-shot producers and have to be restarted explicitly.
     */
    private fun changeLanguage(language: Language) {
        if (_state.value.language == language) return
        _state.update { it.copy(language = language) }
        refreshOptions()
        observeForceWipe()
    }

    private fun refreshServers() {
        coroutineScope.launch {
            if (_state.value.isRefreshing) return@launch
            val searchQuery = _state.value.query.takeIf { it.isNotBlank() }
            val filters = (filtersFlow.first() ?: _state.value.filters?.toDomain(stringProvider))
                ?.asRequestedFor(searchQuery)
            if (filters == null) return@launch
            updateIsRefreshing(true)
            runCatching {
                serverQuerySyncCoordinator.refresh(
                    cacheKey = filters.toCacheKey(searchQuery),
                    filters = filters,
                    searchQuery = searchQuery,
                    force = true
                )
            }.onSuccess {
                pagerGeneration.update { it + 1 }
            }.onFailure { throwable ->
                throwable.rethrowIfCancellation()
                sendSnackbarEvent(
                    throwable.toUserMessage(stringProvider)
                        ?: stringProvider.get(SharedRes.strings.error_fetching_servers)
                )
            }.also {
                updateIsRefreshing(false)
            }
        }
    }

    private fun deleteSearchQueries(query: String?) {
        coroutineScope.launch {
            runCatching {
                if (query != null) deleteSearchQueriesUseCase(query)
                else deleteSearchQueriesUseCase()
            }.onFailure {
                it.rethrowIfCancellation()
                CrashReporter.recordException(it)
                val msg = if (query != null) {
                    stringProvider.get(SharedRes.strings.error_deleting_query)
                } else {
                    stringProvider.get(SharedRes.strings.error_deleting_queries)
                }
                sendSnackbarEvent(msg)
            }
        }
    }

    private fun handleSearch(query: String) {
        if (query.isNotEmpty()) {
            analytics.log(AnalyticsEvent.SearchPerformed(SEARCH_FEATURE))
            coroutineScope.launch {
                runCatching {
                    saveSearchQueryUseCase(
                        SearchQuery(
                            query = query,
                            timestamp = System.now(),
                            id = null
                        )
                    )
                }.onFailure {
                    it.rethrowIfCancellation()
                    CrashReporter.recordException(it)
                    sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_saving_search))
                }.onSuccess {
                    val shouldScroll = _state.value.query != query
                    _state.update { it.copy(query = query) }
                    if (shouldScroll) scrollToTop()
                }
            }
        } else {
            sendSnackbarEvent(stringProvider.get(SharedRes.strings.server_query_cannot_be_empty))
        }
    }

    private fun clearSearchQuery() {
        coroutineScope.launch {
            if (_state.value.query.isNotEmpty()) {
                _state.update { it.copy(query = "") }
                scrollToTop()
            }
        }
    }

    private fun saveIpToClipboard(ipAddress: String?) {
        ipAddress?.let {
            clipboardHandler.copyToClipboard(
                stringProvider.get(SharedRes.strings.server_address),
                "client.connect $it"
            )
            coroutineScope.launch {
                snackbarController.sendEvent(
                    event = SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.saved_to_clipboard,
                            it
                        ),
                        duration = Duration.SHORT
                    )
                )
            }
        } ?: run {
            coroutineScope.launch {
                snackbarController.sendEvent(
                    event = SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.no_ip_available),
                        duration = Duration.SHORT
                    )
                )
            }
        }

    }

    private fun clearFilters() {
        filterSaveJob?.cancel()
        coroutineScope.launch {
            runCatching {
                clearFiltersUseCase()
            }.onSuccess {
                resetFiltersState()
                scrollToTop()
            }.onFailure {
                it.rethrowIfCancellation()
                CrashReporter.recordException(it)
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_clearing_filters))
            }
        }
    }

    private fun resetFiltersState() {
        _state.update { state ->
            val current = state.filters ?: return@update state
            val clearedLists = current.lists.map { it.copy(selectedIndex = null) }
            val clearedCheckboxes = current.checkboxes.map { it.copy(isChecked = false) }
            val clearedRanges = current.ranges.mapIndexed { index, range ->
                range.copy(
                    value = if (index == RANGE_RANKING) ServerQuery.Default.ranking?.toInt() else 0
                )
            }
            val clearedFilters = current.copy(
                lists = clearedLists.toImmutableList(),
                checkboxes = clearedCheckboxes.toImmutableList(),
                ranges = clearedRanges.toImmutableList(),
                filter = ServerFilter.ALL,
                sort = current.sort.copy(selected = persistentListOf(DEFAULT_SORT))
            )
            state.copyWithFilters(clearedFilters)
        }
    }

    private fun navigateToServer(id: Long, name: String) {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(ServerDetails(id, name)))
        }
    }

    /**
     * The follow control on a row.
     *
     * The rules are [FollowServerCoordinator]'s, shared with the detail screen.
     * A row carries no wipe schedule - [ServerListItemUi] has no `nextWipe`, and
     * fetching one per tap would put a network round trip in front of the very
     * friction this control exists to remove - so it is passed as unknown, which
     * the policy reads as "follow now, alert once a schedule shows up".
     */
    private fun toggleFollow(action: ServerAction.OnToggleFollow) {
        if (requiresEmailConfirmation()) {
            showUnconfirmedSnackbar()
            return
        }
        if (!followsInFlight.add(action.id)) return

        coroutineScope.launch {
            try {
                val outcome = followServerCoordinator.toggleFollow(
                    FollowRequest(
                        serverId = action.id,
                        serverName = action.name,
                        isFollowing = action.isFollowing,
                        isSubscribed = null,
                        hasWipeSchedule = null,
                    )
                )
                outcome.limitReached?.let { announceLimit(it) }
                outcome.wipeAlertPrompt?.let { prompt ->
                    _state.update { it.copy(wipeAlertPrompt = prompt) }
                }
                if (outcome.alertsOff) {
                    announceAlertsOff(
                        WipeAlertPrompt(
                            serverId = action.id,
                            serverName = action.name,
                            isSubscribed = null,
                            hasWipeSchedule = null,
                        )
                    )
                }
            } finally {
                followsInFlight.remove(action.id)
            }
        }
    }

    // ---- The first-follow sheet ---------------------------------------------

    private fun acceptWipeAlertPrompt() {
        val prompt = _state.value.wipeAlertPrompt ?: return
        _state.update { it.copy(wipeAlertPrompt = null) }
        wipeAlertPromptJob?.cancel()
        wipeAlertPromptJob = coroutineScope.launch {
            when (val result = followServerCoordinator.acceptWipeAlertPrompt(prompt)) {
                is WipeAlertPromptResult.Allowed -> {
                    result.limitReached?.let { announceLimit(it) }
                    refreshForceWipeReminder()
                    // The follow confirmation was just sent; a second snackbar
                    // on its heels replaces it before it can be read, so the
                    // widget offer waits for a short snackbar's lifetime.
                    delay(WIDGET_OFFER_AFTER_CONFIRMATION_MS)
                    offerWidgetOnce()
                }
                WipeAlertPromptResult.Blocked -> announceNotificationsBlocked()
                WipeAlertPromptResult.Declined -> Unit
            }
        }
    }

    private fun dismissWipeAlertPrompt() {
        val prompt = _state.value.wipeAlertPrompt ?: return
        _state.update { it.copy(wipeAlertPrompt = null) }
        coroutineScope.launch {
            followServerCoordinator.dismissWipeAlertPrompt()
            announceAlertsOff(prompt)
        }
    }

    /**
     * The follow stands, alerts do not: said once, with the sheet as the
     * action. Never a dialog - a snackbar is the one surface that can be
     * ignored without answering.
     */
    private fun announceAlertsOff(prompt: WipeAlertPrompt) {
        sendSnackbarEvent(
            message = stringProvider.get(SharedRes.strings.following_alerts_off),
            actionText = stringProvider.get(SharedRes.strings.turn_on),
            action = { _state.update { it.copy(wipeAlertPrompt = prompt) } },
            duration = Duration.LONG,
        )
    }

    private fun announceNotificationsBlocked() {
        sendSnackbarEvent(
            message = stringProvider.get(SharedRes.strings.notifications_blocked_open_settings),
            actionText = stringProvider.get(SharedRes.strings.settings),
            action = { followServerCoordinator.openSystemSettings() },
            duration = Duration.LONG,
        )
    }

    // ---- The force-wipe reminder bell ---------------------------------------

    private fun toggleForceWipeReminder() {
        val armed = _state.value.forceWipeReminderArmed ?: return
        coroutineScope.launch {
            if (armed) {
                forceWipeReminderCoordinator.disable(AnalyticsEvent.SOURCE_CARD)
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.force_wipe_reminder_off))
                return@launch
            }
            when (forceWipeReminderCoordinator.enable(AnalyticsEvent.SOURCE_CARD)) {
                ForceWipeReminderOutcome.Enabled -> {
                    refreshForceWipeReminder()
                    if (!offerWidgetOnce()) {
                        sendSnackbarEvent(
                            stringProvider.get(SharedRes.strings.force_wipe_reminder_on)
                        )
                    }
                }
                ForceWipeReminderOutcome.Blocked -> announceNotificationsBlocked()
                ForceWipeReminderOutcome.Declined -> sendSnackbarEvent(
                    stringProvider.get(SharedRes.strings.force_wipe_reminder_off)
                )
            }
        }
    }

    /**
     * The one-time home-screen widget offer, made right after alerts come on -
     * the moment the force wipe is already the subject. Returns whether it
     * was made, so the caller can send its own confirmation otherwise.
     */
    private suspend fun offerWidgetOnce(): Boolean {
        if (!forceWipeReminderCoordinator.shouldOfferWidget()) return false
        forceWipeReminderCoordinator.markWidgetOffered()
        sendSnackbarEvent(
            message = stringProvider.get(SharedRes.strings.widget_offer),
            actionText = stringProvider.get(SharedRes.strings.add_widget),
            action = { forceWipeReminderCoordinator.requestWidgetPin() },
            duration = Duration.LONG,
        )
        return true
    }

    /** Mirrors the detail screen's upsell, aimed back at the list. */
    private fun announceLimit(limit: AnalyticsEvent.Limit) {
        val isAnonymous = currentUser?.provider?.isAnonymous == true
        analytics.log(AnalyticsEvent.LimitHit(limit = limit, isAnonymous = isAnonymous))
        val message = when (limit) {
            AnalyticsEvent.Limit.NOTIFICATION -> if (isAnonymous) {
                stringProvider.get(SharedRes.strings.anonymous_notification_limit_reached)
            } else {
                stringProvider.get(SharedRes.strings.notification_limit_reached)
            }

            else -> if (isAnonymous) {
                stringProvider.get(SharedRes.strings.anonymous_favourite_limit_reached)
            } else {
                stringProvider.get(SharedRes.strings.favourite_limit_reached)
            }
        }
        // No action button. Neither buying Pro nor creating an account raises
        // the follow ceiling any more - the server applies the same limit to
        // everyone, and it sits where no real user reaches it. Offering the
        // paywall here would sell something Pro does not do. The message says
        // what actually resolves it: remove one to add another.
        sendSnackbarEvent(
            message = message,
            duration = Duration.LONG,
        )
    }

    private fun navigateSubscription() {
        coroutineScope.launch {
            val destination = if (currentUser?.provider?.isAnonymous == true) {
                UpgradeAccount(ServerList)
            } else {
                Subscription(source = ServerList)
            }
            _uiEvent.send(UiEvent.Navigate(destination))
        }
    }

    private fun requiresEmailConfirmation(): Boolean {
        return currentUser?.provider?.isPasswordBased == true && !emailConfirmed
    }

    private fun showUnconfirmedSnackbar() {
        sendSnackbarEvent(
            message = stringProvider.get(SharedRes.strings.email_not_confirmed),
            actionText = stringProvider.get(SharedRes.strings.resend),
            action = {
                coroutineScope.launch {
                    _uiEvent.send(UiEvent.Navigate(ConfirmEmail(source = ServerList)))
                }
            },
            duration = Duration.LONG,
        )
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

    private fun scrollToTop() {
        _state.update { it.copy(scrollToIndex = 0) }
    }

    private fun updateIsLoadingFilters(loading: Boolean) {
        _state.update {
            it.copy(
                isLoadingFilters = loading
            )
        }
    }

    private fun updateIsRefreshing(refreshing: Boolean) {
        _state.update {
            it.copy(
                isRefreshing = refreshing
            )
        }
    }

    private fun updateDropdown(index: Int, selectedIndex: Int?) {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            val updatedLists = current.lists.toMutableList()
            val option = updatedLists.getOrNull(index) ?: return@update state
            if (index == 1) {
                val regionOpt = updatedLists.getOrNull(2)
                val newFlag = selectedIndex
                    ?.let { option.options.getOrNull(it) }
                    ?.let { Flag.fromDisplayName(it) }
                val region = regionOpt?.selectedIndex?.let { idx ->
                    regionOpt.options.getOrNull(idx)?.let {
                        Region.fromDisplayName(it, stringProvider)
                    }
                }
                val countryRegion = newFlag?.let { CountryRegionMapper.regionForFlag(it) }
                if (region != null && countryRegion != region) {
                    regionOpt.let { updatedLists[2] = it.copy(selectedIndex = null) }
                }
            }
            if (index == 2) {
                val countryOpt = updatedLists.getOrNull(1)
                val newRegion = selectedIndex
                    ?.let { option.options.getOrNull(it) }
                    ?.let { Region.fromDisplayName(it, stringProvider) }
                val flag = countryOpt?.selectedIndex?.let { idx ->
                    countryOpt.options.getOrNull(idx)?.let { Flag.fromDisplayName(it) }
                }
                val flagRegion = flag?.let { CountryRegionMapper.regionForFlag(it) }
                if (newRegion != null && flagRegion != null && flagRegion != newRegion) {
                    countryOpt.let { updatedLists[1] = it.copy(selectedIndex = null) }
                }
            }
            updatedLists[index] = option.copy(selectedIndex = selectedIndex)
            if (updatedLists == current.lists) {
                return@update state
            }
            didChange = true
            state.copyWithFilters(current.copy(lists = updatedLists.toImmutableList()))
        }
        if (!didChange) return
        saveFilters()
    }

    private fun updateCheckbox(index: Int, isChecked: Boolean) {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            val updated = current.checkboxes.withCheckbox(index, isChecked) ?: return@update state
            didChange = true
            state.copyWithFilters(current.copy(checkboxes = updated))
        }
        if (!didChange) return
        saveFilters()
        scrollToTop()
    }

    private fun updateRange(index: Int, value: Int?) {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            val updated = current.ranges.toMutableList()
            val option = updated.getOrNull(index) ?: return@update state
            val currentValue = option.value.normalizedRangeFilterValue()
            val newValue = value.normalizedRangeFilterValue()
            if (currentValue == newValue) {
                return@update state
            }
            updated[index] = option.copy(value = value)
            didChange = true
            state.copyWithFilters(current.copy(ranges = updated.toImmutableList()))
        }
        if (!didChange) return
        saveFilters()
        scrollToTop()
    }

    private fun Int?.normalizedRangeFilterValue(): Int? = this?.takeIf { it != 0 }

    private fun saveFilters() {
        val picked = _state.value.filters ?: return
        filterSaveJob?.cancel()
        filterSaveJob = coroutineScope.launch {
            delay(FILTER_SAVE_DEBOUNCE_MS.milliseconds)
            runCatching {
                // No filter_applied here: this runs for every chip, tab and sort
                // change. The sheet decides it once, when it closes.
                val saved = filtersFlow.first()
                val current = picked.toDomain(stringProvider, saved)
                if (saved != current) {
                    saveFiltersUseCase(current)
                }
            }.onFailure {
                it.rethrowIfCancellation()
                CrashReporter.recordException(it)
                sendSnackbarEvent(stringProvider.get(SharedRes.strings.error_saving_filters))
            }
        }
    }

    // ---- The filter sheet ---------------------------------------------------

    private fun openFilterSheet() {
        filterSheetBaseline = _state.value.filters?.toDomain(stringProvider)?.withoutSortAndTab()
    }

    /**
     * Apply and a dismissal alike. The sheet saves each change as it is made, so
     * closing it is the moment the picks count as applied: `filter_applied` is
     * logged here, once per visit, with the count the sheet was left with - and
     * only when a filter dimension differs from when it opened, so a chip
     * toggled on and off again, or a sort-only change, logs nothing. A sheet
     * opened before the filters had loaded has no baseline and is not counted.
     */
    private fun closeFilterSheet() {
        val baseline = filterSheetBaseline ?: return
        filterSheetBaseline = null
        val applied = _state.value.filters?.toDomain(stringProvider) ?: return
        if (applied.withoutSortAndTab() == baseline) return
        analytics.log(AnalyticsEvent.FilterApplied(applied.activeDimensionCount()))
    }

    private fun updateFilter(filter: ServerFilter) {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            // Picking a tab dismisses the "Wiping soon" shortcut: its next-wipe
            // key leaves the sort, while sorts picked in the sheet stay.
            val nextWipeIndex = Order.selectable.indexOf(Order.NEXT_WIPE)
            val newSelected = current.sort.selected
                .filterNot { it == nextWipeIndex }
                .orDefaultSort()
            if (current.filter == filter && newSelected == current.sort.selected) {
                return@update state
            }
            didChange = true
            state.copyWithFilters(
                current.copy(
                    filter = filter,
                    sort = current.sort.copy(selected = newSelected)
                )
            )
        }
        if (!didChange) return
        saveFilters()
        scrollToTop()
    }

    private fun selectWipingSoon() {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            if (current.wipingSoonActive()) {
                return@update state
            }
            didChange = true
            // The chip is a preset — every server, soonest wipe first — so it
            // resets the tab and replaces whatever sort the sheet held.
            state.copyWithFilters(
                current.copy(
                    filter = ServerFilter.ALL,
                    sort = current.sort.copy(
                        selected = persistentListOf(Order.selectable.indexOf(Order.NEXT_WIPE)),
                    ),
                )
            )
        }
        if (!didChange) return
        saveFilters()
        scrollToTop()
    }

    private fun toggleSort(index: Int) {
        var didChange = false
        _state.update { state ->
            val current = state.filters ?: return@update state
            if (index !in Order.selectable.indices) return@update state
            val toggled = current.sort.toggled(index)
            if (toggled == current.sort) return@update state
            didChange = true
            state.copyWithFilters(current.copy(sort = toggled))
        }
        if (!didChange) return
        saveFilters()
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                _state.update { it.copy(isConnected = connected) }
            }
            .launchIn(coroutineScope)
    }

    // Surfaces the API-reported match count (total_items) for the currently applied
    // filters. Emits null until the first fetch for a given filter combination lands,
    // which the sheet renders as "count unknown".
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeResultCount() {
        resultCountJob?.cancel()

        resultCountJob = combine(filtersFlow, queryFlow) { filters, query ->
            // Must derive the key exactly as `paging` and GetPagedServersUseCase
            // do, or it differs from the one the mediator writes under and the
            // count never appears.
            filters?.asRequestedFor(query)?.toCacheKey(query)
        }
            .distinctUntilChanged()
            .flatMapLatest { cacheKey ->
                if (cacheKey == null) {
                    flowOf<Int?>(null)
                } else {
                    serverQuerySyncCoordinator.observeResultCount(cacheKey)
                }
            }
            // A filter toggle swaps the cache key, and the new key reads as
            // "count unknown" for the few frames (or the one network round
            // trip) until its total lands. Emitting that null immediately
            // flips the sheet's apply button to its fallback label and back —
            // hold nulls briefly so only a genuinely unknown count shows.
            .transformLatest { count ->
                if (count == null) {
                    delay(RESULT_COUNT_UNKNOWN_GRACE_MS.milliseconds)
                }
                emit(count)
            }
            .distinctUntilChanged()
            .onEach { count ->
                _state.update { it.copy(resultCount = count) }
            }
            .launchIn(coroutineScope)
    }

    private companion object {
        const val SEARCH_FEATURE = "servers"

        /**
         * Below this the force-wipe banner escalates. A day out is when the
         * countdown stops being trivia and starts being a plan - it is the
         * window in which people decide whether to keep building.
         */
        const val IMMINENT_THRESHOLD_HOURS = 24
    }
}

/**
 * The query with the sort and the All/Favourites/Subscribed tab reset, leaving
 * only the filter dimensions - what the filter sheet compares to decide whether
 * anything was applied.
 */
private fun ServerQuery.withoutSortAndTab(): ServerQuery =
    copy(orders = emptyList(), filter = ServerFilter.ALL)

/**
 * How many filter dimensions the user has actually set. `order` and `filter`
 * are excluded: they are the sort and the All/Favourites/Subscribed tab, not
 * filters. So is the ranking cap the list opens on, which nobody picked.
 */
private fun ServerQuery.activeDimensionCount(): Int = listOf(
    ranking.takeIf { it != ServerQuery.Default.ranking }, modded, playerCount, map, flag,
    region, groupLimit, difficulty, wipeSchedule, official, verified,
).count { it != null }
