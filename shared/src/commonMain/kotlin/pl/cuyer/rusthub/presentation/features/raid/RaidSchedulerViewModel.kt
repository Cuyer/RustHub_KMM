package pl.cuyer.rusthub.presentation.features.raid

import dev.icerock.moko.permissions.DeniedAlwaysException
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.RequestCanceledException
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.CreateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.presentation.navigation.RaidDetail
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UiEvent.*
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.SteamPresenceScheduler
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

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
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val steamPresenceScheduler: SteamPresenceScheduler,
    private val permissionsController: PermissionsController,
) : BaseViewModel() {

    private var recentlyDeleted: List<Raid> = emptyList()
    private var exactAlarmPermissionMessageShown = false
    private var notificationPermissionMessageShown = false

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
    private var userJob: Job? = null

    init {
        observeUser()
        observeConnectivity()
        refreshSubscription()
    }

    fun onAction(action: RaidSchedulerAction) {
        when (action) {
            RaidSchedulerAction.OnAddClick -> onAddClicked()
            is RaidSchedulerAction.OnRaidLongClick -> toggleSelection(action.id)
            is RaidSchedulerAction.OnRaidSwiped -> deleteRaids(listOf(action.id))
            is RaidSchedulerAction.OnMoveRaid -> moveRaid(action.from, action.to)
            RaidSchedulerAction.OnDeleteSelected -> deleteRaids(_state.value.selectedIds.toList())
            RaidSchedulerAction.OnEditSelected -> editSelected()
            RaidSchedulerAction.OnRefresh -> refreshData()
            RaidSchedulerAction.OnResume -> refreshData()
            is RaidSchedulerAction.OnNavigateToRaid -> navigateToRaid(raid = action.raid)
            RaidSchedulerAction.OnUpgradeClick -> coroutineScope.launch {
                val user = getUserUseCase().first()
                when {
                    user == null -> return@launch
                    !user.emailConfirmed -> {
                        _uiEvent.send(Navigate(ConfirmEmail(source = RaidScheduler)))
                    }
                    user.provider == AuthProvider.ANONYMOUS -> {
                        _uiEvent.send(Navigate(UpgradeAccount(Subscription(source = RaidScheduler))))
                    }

                    else -> {
                        _uiEvent.send(Navigate(Subscription(source = RaidScheduler)))
                    }
                }
            }
        }
    }

    private fun onAddClicked() {
        val current = _state.value
        if (!current.isPro && current.raids.isNotEmpty()) {
            coroutineScope.launch {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.raids_free_limit_reached),
                        action = SnackbarAction(
                            name = stringProvider.get(SharedRes.strings.upgrade),
                        ) {
                            coroutineScope.launch {
                                val user = getUserUseCase().first()
                                when {
                                    user == null -> return@launch
                                    !user.emailConfirmed -> {
                                        _uiEvent.send(Navigate(ConfirmEmail(source = RaidScheduler)))
                                    }
                                    user.provider == AuthProvider.ANONYMOUS -> {
                                        _uiEvent.send(Navigate(UpgradeAccount(Subscription(source = RaidScheduler))))
                                    }

                                    else -> {
                                        _uiEvent.send(Navigate(Subscription(source = RaidScheduler)))
                                    }
                                }
                            }
                        },
                        duration = Duration.LONG,
                    )
                )
            }
            return
        }
        coroutineScope.launch { _uiEvent.send(Navigate(RaidForm())) }
    }

    private fun refreshSubscription() {
        subscriptionJob?.cancel()
        subscriptionJob = coroutineScope.launch {
            val user = getUserUseCase().first()
            if (user == null) {
                _state.update { it.copy(isPro = true, subscriptionKnown = false) }
                return@launch
            }
            getActiveSubscriptionUseCase()
                .catchAndLog {
                    _state.update { it.copy(isPro = true, subscriptionKnown = false) }
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            _state.update {
                                it.copy(
                                    isPro = result.data.grantsAdFreeAccess(),
                                    subscriptionKnown = true,
                                )
                            }
                        }
                        is Result.Error -> {
                            _state.update { it.copy(isPro = true, subscriptionKnown = false) }
                        }
                    }
                }
        }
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
        loadRaids()
        refreshSubscription()
        refreshUser()
    }

    private fun observeUser() {
        userJob?.cancel()
        userJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { refreshSubscription() }
            .launchIn(coroutineScope)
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
                steamPresenceScheduler.startNow()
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
                                            if (raid.hasTrackedPlayers()) {
                                                steamPresenceScheduler.ensureMonitoringScheduled()
                                            }
                                        }
                                    }.awaitAll()
                                    recentlyDeleted = emptyList()
                                    loadRaids()
                                }.onFailure { e ->
                                    val cause = (e as? CancellationException)?.cause ?: e
                                    coroutineScope.launch {
                                        snackbarController.sendEvent(
                                            SnackbarEvent(
                                                message = cause.toUserMessage(stringProvider)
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
                val cause = (e as? CancellationException)?.cause ?: e
                coroutineScope.launch {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = cause.toUserMessage(stringProvider)
                                ?: stringProvider.get(SharedRes.strings.error_unknown),
                            duration = Duration.SHORT,
                        )
                    )
                }
            }
        }
    }

    // observeRaids() removed: view model uses single-shot `loadRaids()` invoked by UI (OnRefresh / ON_RESUME)

    private fun loadRaids() {
        loadJob?.cancel()
        loadJob = coroutineScope.launch {
            _state.update { it.copy(isRefreshing = true, hasError = false) }
            try {
                val result = try {
                    getRaidsUseCase().first()
                } catch (e: Exception) {
                    // Flow failed before emitting result
                    throw e
                }

                ensureActive()
                when (result) {
                    is Result.Success -> {
                        val raids = result.data
                        // update raids first so UI can render placeholders
                        _state.update { it.copy(raids = raids.toImmutableList(), isRefreshing = false, hasError = false) }
                        syncPresenceMonitoring(raids)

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
                                        // network or other error while fetching users — keep existing users and add placeholders
                                        val notFound = ids.associateWith { null }
                                        _state.update { it.copy(users = (it.users + notFound).toImmutableMap()) }
                                        // show snackbar only for non-connectivity errors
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
                            // offline or temporary service issue — show cached raids if any, don't mark as error
                            _state.update { it.copy(isRefreshing = false, hasError = false) }
                        } else {
                            _state.update { it.copy(isRefreshing = false, hasError = true) }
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
                // pass cancellation through
                throw e
            } catch (e: Exception) {
                val cause = (e as? CancellationException)?.cause ?: e
                _state.update { it.copy(isRefreshing = false, hasError = true) }
                coroutineScope.launch {
                    snackbarController.sendEvent(
                        SnackbarEvent(
                            message = cause.toUserMessage(stringProvider)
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

    private suspend fun syncPresenceMonitoring(raids: List<Raid>) {
        val nowSeconds = Clock.System.now().epochSeconds
        val hasTrackableRaid = raids.any { it.shouldTrackPresence(nowSeconds) }
        if (hasTrackableRaid) {
            steamPresenceScheduler.ensureMonitoringScheduled()
            showMissingMonitoringPermissionMessages()
        } else {
            steamPresenceScheduler.startNow()
        }
    }

    private suspend fun showMissingMonitoringPermissionMessages() {
        if (!alarmScheduler.canScheduleExactAlarms() && !exactAlarmPermissionMessageShown) {
            exactAlarmPermissionMessageShown = true
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(
                        SharedRes.strings.raid_presence_exact_alarm_permission_required
                    ),
                    action = SnackbarAction(
                        name = stringProvider.get(SharedRes.strings.settings),
                        action = alarmScheduler::requestExactAlarmPermission,
                    ),
                    duration = Duration.LONG,
                )
            )
        }

        val notificationGranted = runCatching {
            permissionsController.isPermissionGranted(Permission.REMOTE_NOTIFICATION)
        }.getOrDefault(false)
        if (!notificationGranted && !notificationPermissionMessageShown) {
            notificationPermissionMessageShown = true
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(
                        SharedRes.strings.raid_monitoring_notification_permission_required
                    ),
                    action = SnackbarAction(
                        name = stringProvider.get(SharedRes.strings.settings),
                        action = ::requestMonitoringNotificationPermission,
                    ),
                    duration = Duration.LONG,
                )
            )
        }
    }

    private fun requestMonitoringNotificationPermission() {
        coroutineScope.launch {
            runCatching {
                permissionsController.providePermission(Permission.REMOTE_NOTIFICATION)
            }.onFailure { e ->
                when (e) {
                    is DeniedAlwaysException -> permissionsController.openAppSettings()
                    is RequestCanceledException -> Unit
                    else -> Unit
                }
            }
        }
    }

    private fun Raid.shouldTrackPresence(nowSeconds: Long): Boolean {
        val raidSeconds = dateTime.toInstant(TimeZone.currentSystemDefault()).epochSeconds
        return raidSeconds > nowSeconds && steamIds.isNotEmpty()
    }

    private fun Raid.hasTrackedPlayers(): Boolean = steamIds.isNotEmpty()
}
