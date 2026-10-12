package pl.cuyer.rusthub.presentation.features.raid

import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.anonymous_raids_free_limit_reached
import pl.cuyer.rusthub.create_new_account
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.raids_deleted
import pl.cuyer.rusthub.raids_free_limit_reached
import pl.cuyer.rusthub.resend
import pl.cuyer.rusthub.subscription
import pl.cuyer.rusthub.undo
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.usecase.CreateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import pl.cuyer.rusthub.domain.usecase.GetRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.presentation.model.RaidTimingUi
import pl.cuyer.rusthub.presentation.model.toTimingUi
import pl.cuyer.rusthub.presentation.model.untilNextRaidMinuteTick
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.RaidDetail
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UiEvent.Navigate
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import io.github.aakira.napier.Napier
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class RaidSchedulerViewModel(
    private val getRaidsUseCase: GetRaidsUseCase,
    private val observeRaidsUseCase: ObserveRaidsUseCase,
    private val deleteRaidUseCase: DeleteRaidUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val createRaidUseCase: CreateRaidUseCase,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val alarmScheduler: AlarmScheduler,
    private val connectivityObserver: ConnectivityObserver,
    private val getProStatusUseCase: GetProStatusUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val analytics: AppAnalytics,
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
) : BaseViewModel() {

    /** Server-reported ceiling; see RaidFormViewModel for why it is cached. */
    private var raidLimit: Int = FreeTierLimits.RAIDS

    private var recentlyDeleted: List<Raid> = emptyList()

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(RaidSchedulerState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var loadJob: Job? = null
    private var deleteJob: Job? = null
    private var connectivityJob: Job? = null
    private var subscriptionJob: Job? = null
    private var refreshUserJob: Job? = null
    private var timingJob: Job? = null

    init {
        getUserPreferencesUseCase()
            .map { it.limits.raids }
            .distinctUntilChanged()
            .onEach { limit ->
                raidLimit = limit
                _state.update { it.copy(raidLimit = limit) }
            }
            .launchIn(coroutineScope)
        observeConnectivity()
        observeProStatus()
        observeRaidTimings()
    }

    /**
     * Re-emits every raid's countdown on the minute. Aligned to the soonest raid's own boundary so
     * the value changes when its minute rolls over rather than drifting from when the screen opened.
     */
    private fun observeRaidTimings() {
        timingJob?.cancel()
        timingJob = coroutineScope.launch {
            while (isActive) {
                val now = Clock.System.now()
                val raids = _state.value.raids
                _state.update { state -> state.copy(raidTimings = raids.toTimings(now)) }
                val nextTick = raids
                    .minOfOrNull { raid -> raid.untilNextRaidMinuteTick(now) }
                    ?: 1.minutes
                delay(nextTick)
            }
        }
    }

    /** One clock read for the whole list, so no two rows straddle a minute boundary. */
    private fun List<Raid>.toTimings(now: Instant): ImmutableMap<String, RaidTimingUi> =
        associate { raid -> raid.id to raid.toTimingUi(stringProvider, now) }.toImmutableMap()

    fun onAction(action: RaidSchedulerAction) {
        when (action) {
            RaidSchedulerAction.OnAddClick -> onAddClicked()
            is RaidSchedulerAction.OnRaidLongClick -> toggleSelection(action.id)
            is RaidSchedulerAction.OnRaidSwiped -> deleteRaids(listOf(action.id))
            is RaidSchedulerAction.OnMoveRaid -> moveRaid(action.from, action.to)
            RaidSchedulerAction.OnDeleteSelected -> deleteRaids(_state.value.selectedIds.toList())
            RaidSchedulerAction.OnClearSelection -> clearSelection()
            RaidSchedulerAction.OnEditSelected -> editSelected()
            RaidSchedulerAction.OnRefresh -> refreshData()
            RaidSchedulerAction.OnResume -> refreshData()
            is RaidSchedulerAction.OnNavigateToRaid -> navigateToRaid(raid = action.raid)
            RaidSchedulerAction.OnUpgradeClick -> navigateToEntitlementAction()
            RaidSchedulerAction.OnSeedDemoRaids -> seedDemoRaids()
            RaidSchedulerAction.OnAutomatedRun -> presentAsPro()
        }
    }

    /**
     * Screenshot fixture, the other half of [seedDemoRaids]: the scheduler
     * presents as PRO for the rest of this view model's life. Every later
     * subscription answer is ignored, since the store's answer for the
     * automation guest is "free" and would put the banner back.
     */
    private var presentAsPro = false

    private fun presentAsPro() {
        presentAsPro = true
        _state.update { it.copy(isPro = true, subscriptionKnown = true) }
    }

    private fun applySubscription(isPro: Boolean, subscriptionKnown: Boolean) {
        if (presentAsPro) return
        _state.update { it.copy(isPro = isPro, subscriptionKnown = subscriptionKnown) }
    }

    private var demoSeedJob: Job? = null

    /**
     * Screenshot fixture: three raids over the coming week, written through the
     * ordinary create path so the list, the timings and the limit all see
     * them as real. Once per view model, whatever the outcome, so a failing
     * create cannot loop with the screen's effect. Reminders stay off, since a
     * guest is not PRO and the alarm scheduler must not be asked for them.
     */
    private fun seedDemoRaids() {
        if (demoSeedJob != null || _state.value.raids.isNotEmpty()) return
        demoSeedJob = coroutineScope.launch {
            val zone = TimeZone.currentSystemDefault()
            val now = Clock.System.now()
            val seeds = listOf(
                Triple("Rocket raid on the compound", 1.days + 2.hours, "Bring 8 rockets and 40 explosive ammo. Meet at the outpost first."),
                Triple("Sulfur run before wipe", 3.days + 4.hours, "Quarry, then the bandit camp for the last stacks."),
                Triple("Counter-raid at Airfield", 5.days + 1.hours, "Their base is open on the east wall since the last fight."),
            )
            runCatching {
                seeds.forEachIndexed { index, (name, offset, description) ->
                    val at = (now + offset).toLocalDateTime(zone)
                    val raid = Raid(
                        id = "demo-${now.toEpochMilliseconds()}-$index",
                        name = name,
                        dateTime = LocalDateTime(at.year, at.month, at.day, hour = 20, minute = 0),
                        steamIds = persistentListOf(),
                        description = description,
                    )
                    createRaidUseCase(raid).collect { result ->
                        if (result is Result.Error) throw result.exception
                    }
                }
            }.onFailure { e ->
                e.rethrowIfCancellation()
                Napier.w(tag = "RaidSchedulerViewModel", message = "demo raid seed failed: $e")
            }
            loadRaids(initial = false)
        }
    }

    private fun onAddClicked() {
        val current = _state.value
        if (!current.isPro && current.raids.size >= raidLimit) {
            showRaidLimitSnackbar()
            return
        }
        coroutineScope.launch { _uiEvent.send(Navigate(RaidForm())) }
    }

    private fun showRaidLimitSnackbar() {
        coroutineScope.launch {
            val user = getUserUseCase().first()
            analytics.log(
                AnalyticsEvent.LimitHit(
                    limit = AnalyticsEvent.Limit.RAID,
                    isAnonymous = user?.provider?.isAnonymous == true,
                )
            )
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = raidLimitMessage(user),
                    action = entitlementSnackbarAction(user),
                    duration = Duration.LONG,
                )
            )
        }
    }

    private fun raidLimitMessage(user: User?): String {
        return if (user?.provider?.isAnonymous == true) {
            stringProvider.get(SharedRes.strings.anonymous_raids_free_limit_reached)
        } else {
            stringProvider.get(SharedRes.strings.raids_free_limit_reached, raidLimit)
        }
    }

    private fun entitlementSnackbarAction(user: User?): SnackbarAction? {
        user ?: return null
        return SnackbarAction(entitlementActionLabel(user)) {
            navigateToEntitlementAction()
        }
    }

    private fun entitlementActionLabel(user: User): String {
        return when {
            user.provider.isAnonymous -> stringProvider.get(SharedRes.strings.create_new_account)
            requiresEmailConfirmation(user) -> stringProvider.get(SharedRes.strings.resend)
            else -> stringProvider.get(SharedRes.strings.subscription)
        }
    }

    private fun navigateToEntitlementAction() {
        coroutineScope.launch {
            navigateToEntitlementAction(getUserUseCase().first())
        }
    }

    private suspend fun navigateToEntitlementAction(user: User?) {
        when {
            user == null -> Unit
            user.provider.isAnonymous -> _uiEvent.send(Navigate(UpgradeAccount(RaidScheduler)))
            requiresEmailConfirmation(user) -> {
                _uiEvent.send(Navigate(ConfirmEmail(source = RaidScheduler)))
            }
            else -> _uiEvent.send(Navigate(Subscription(source = RaidScheduler)))
        }
    }

    private fun requiresEmailConfirmation(user: User): Boolean {
        return user.provider.isPasswordBased && !user.emailConfirmed
    }

    /**
     * PRO comes from the backend flag on the local user row, never from the
     * RevenueCat entitlement stream: the server is what the store webhook
     * reaches, what revokes on expiry, and what enforces the raid ceiling on
     * every call anyway. RevenueCat only signals that something changed.
     *
     * Fail-open is preserved: an unresolved verdict ([ProStatus.UNKNOWN], i.e.
     * no user row yet) keeps the limit lifted rather than locking a paying
     * user out over a transient gap.
     */
    private fun observeProStatus() {
        subscriptionJob?.cancel()
        subscriptionJob = getProStatusUseCase()
            .catchAndLog { applySubscription(isPro = true, subscriptionKnown = false) }
            .onEach { status ->
                applySubscription(
                    isPro = status.grantsProFeatures,
                    subscriptionKnown = status.isResolved,
                )
            }
            .launchIn(coroutineScope)
    }

    private fun refreshUser() {
        refreshUserJob?.cancel()
        refreshUserJob = coroutineScope.launch {
            refreshUserUseCase()
                .catchAndLog { }
                .collectLatest { }
        }
    }

    private fun refreshData() {
        loadRaids(initial = _state.value.raids.isEmpty())
        // Pulls `/me` so the backend's verdict lands on the user row; the PRO
        // flow above is derived from that row and reacts on its own.
        refreshUser()
    }

    private fun editSelected() {
        coroutineScope.launch {
            val raid = _state.value.raids.firstOrNull { it.id in _state.value.selectedIds }
            if (raid != null) {
                _uiEvent.send(Navigate(RaidForm(raid)))
            }
        }
    }

    private fun navigateToRaid(raid: Raid) {
        coroutineScope.launch {
            _uiEvent.send(Navigate(RaidDetail(raid)))
        }
    }

    private fun clearSelection() {
        _state.update { it.copy(selectedIds = persistentSetOf()) }
    }

    private fun toggleSelection(id: String) {
        _state.update { state ->
            val new = state.selectedIds.toMutableSet()
            if (!new.add(id)) {
                new.remove(id)
            }
            state.copy(selectedIds = new.toImmutableSet())
        }
    }

    private fun moveRaid(from: Int, to: Int) {
        _state.update { state ->
            val raids = state.raids.toMutableList()
            if (from in raids.indices) {
                val raid = raids.removeAt(from)
                val target = to.coerceIn(0, raids.size)
                raids.add(target, raid)
            }
            state.copy(raids = raids.toImmutableList())
        }
    }

    private fun deleteRaids(ids: List<String>) {
        if (ids.isEmpty()) return
        val raidsToDelete = _state.value.raids.filter { it.id in ids }
        deleteJob?.cancel()
        deleteJob = coroutineScope.launch {
            recentlyDeleted = raidsToDelete
            raidsToDelete.forEach { alarmScheduler.cancel(it) }
            runCatching {
                ids.map { id ->
                    async {
                        deleteRaidUseCase(id).collect { result ->
                            if (result is Result.Error) throw result.exception
                        }
                    }
                }.awaitAll()
                _state.update { it.copy(selectedIds = persistentSetOf(), raids = it.raids.filterNot { raid -> raid.id in ids }.toImmutableList()) }
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.raids_deleted, ids.size),
                        action = SnackbarAction(stringProvider.get(SharedRes.strings.undo)) {
                            coroutineScope.launch {
                                runCatching {
                                    recentlyDeleted.map { raid ->
                                        async {
                                            createRaidUseCase(raid).collect { res ->
                                                if (res is Result.Error) throw res.exception
                                            }
                                            alarmScheduler.cancel(raid)
                                            if (raid.raidStartReminderEnabled && _state.value.isPro) {
                                                alarmScheduler.schedule(raid)
                                            }
                                        }
                                    }.awaitAll()
                                    recentlyDeleted = emptyList()
                                    loadRaids(initial = false)
                                }.onFailure { e ->
                                    e.rethrowIfCancellation()
                                    coroutineScope.launch {
                                        snackbarController.sendEvent(
                                            SnackbarEvent(
                                                message = e.toUserMessage(stringProvider)
                                                    ?: stringProvider.get(SharedRes.strings.error_unknown),
                                                duration = Duration.SHORT,
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        duration = Duration.LONG,
                    )
                )
            }.onFailure { e ->
                e.rethrowIfCancellation()
                coroutineScope.launch {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = e.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.error_unknown),
                            duration = Duration.SHORT,
                        )
                    )
                }
            }
        }
    }

    // observeRaids() removed: view model uses single-shot `loadRaids()` invoked by UI (OnRefresh / ON_RESUME)

    private fun loadRaids(initial: Boolean) {
        loadJob?.cancel()
        loadJob = coroutineScope.launch {
            _state.update { state ->
                state.copy(
                    isInitialLoading = if (initial) true else state.isInitialLoading,
                    isRefreshing = if (initial) false else true,
                    hasError = false,
                )
            }
            try {
                val result = try {
                    getRaidsUseCase().first()
                } catch (e: Exception) {
                    // Flow failed before emitting result
                    throw e
                }
                when (result) {
                    is Result.Success -> {
                        val raids = result.data
                        val now = Clock.System.now()
                        _state.update {
                            it.copy(
                                raids = raids.toImmutableList(),
                                raidTimings = raids.toTimings(now),
                                isInitialLoading = false,
                                isRefreshing = false,
                                hasError = false,
                            )
                        }

                        val ids = raids.flatMap { it.steamIds }.distinct()
                        if (ids.isNotEmpty()) {
                            // If offline, skip fetching steam users and fill placeholders
                            if (!state.value.isConnected) {
                                val notFound = ids.associateWith { null }
                                _state.update { it.copy(users = (it.users + notFound).toImmutableMap()) }
                            } else {
                                when (val usersRes = searchSteamUserUseCase(ids).first()) {
                                    is Result.Success -> {
                                        val fetched = usersRes.data.associateBy { it.steamId }
                                        val notFound = ids
                                            .filter { it !in fetched.keys }
                                            .associateWith { null }
                                        _state.update { it.copy(users = (it.users + fetched + notFound).toImmutableMap()) }
                                    }
                                    is Result.Error -> {
                                        val notFound = ids.associateWith { null }
                                        _state.update { it.copy(users = (it.users + notFound).toImmutableMap()) }
                                        if (usersRes.exception !is ConnectivityException && usersRes.exception !is ServiceUnavailableException) {
                                            snackbarController.sendEvent(
                                                SnackbarEvent(
                                                    message = usersRes.exception.toUserMessage(stringProvider)
                                                        ?: stringProvider.get(SharedRes.strings.error_unknown),
                                                    duration = Duration.SHORT,
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is Result.Error -> {
                        if (result.exception is ConnectivityException || result.exception is ServiceUnavailableException) {
                            _state.update {
                                it.copy(
                                    isInitialLoading = false,
                                    isRefreshing = false,
                                    hasError = false,
                                )
                            }
                        } else {
                            _state.update {
                                it.copy(
                                    isInitialLoading = false,
                                    isRefreshing = false,
                                    hasError = true,
                                )
                            }
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = result.exception.toUserMessage(stringProvider)
                                        ?: stringProvider.get(SharedRes.strings.error_unknown),
                                    duration = Duration.SHORT,
                                )
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isInitialLoading = false,
                        isRefreshing = false,
                        hasError = true,
                    )
                }
                coroutineScope.launch {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = e.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.error_unknown),
                            duration = Duration.SHORT,
                        )
                    )
                }
            }
        }
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                val wasDisconnected = state.value.isConnected.not() && connected
                _state.update { it.copy(isConnected = connected) }
                if (wasDisconnected) {
                    refreshData()
                }
            }
            .launchIn(coroutineScope)
    }

}
