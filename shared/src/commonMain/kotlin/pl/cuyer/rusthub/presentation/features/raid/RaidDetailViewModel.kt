package pl.cuyer.rusthub.presentation.features.raid

import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.presence_collecting
import pl.cuyer.rusthub.presence_collecting_next_refresh
import pl.cuyer.rusthub.presence_data_stale
import pl.cuyer.rusthub.presence_last_hours
import pl.cuyer.rusthub.presence_last_hours_now
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamPresenceResult
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
import pl.cuyer.rusthub.domain.usecase.FetchSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveSteamUsersUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.presentation.model.toTimingUi
import pl.cuyer.rusthub.presentation.model.untilNextRaidMinuteTick
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class RaidDetailViewModel(
    raid: Raid,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val observeSteamUsersUseCase: ObserveSteamUsersUseCase,
    private val observeSteamPresenceUseCase: ObserveSteamPresenceUseCase,
    private val fetchSteamPresenceUseCase: FetchSteamPresenceUseCase,
    private val deleteRaidUseCase: DeleteRaidUseCase,
    private val observeRaidsUseCase: ObserveRaidsUseCase,
    private val alarmScheduler: AlarmScheduler,
    private val connectivityObserver: ConnectivityObserver,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val raidId = raid.id

    private val _state = MutableStateFlow(
        raid.toDetailState(DEFAULT_PRESENCE_WINDOW_HOURS)
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var refreshJob: Job? = null
    private var usersJob: Job? = null
    private var presenceJob: Job? = null
    private var connectivityJob: Job? = null
    private var timingJob: Job? = null
    private var hasObservedUsers: Boolean = raid.steamIds.isEmpty()

    /** Set once a refresh completes, so a resume never re-flashes the skeleton over loaded rows. */
    private var hasLoadedOnce: Boolean = false

    init {
        observeConnectivity()
        observeUsers(raid.steamIds)
        // Same bounds the initial state was built with, so the collector and the state agree.
        observePresence(
            steamIds = raid.steamIds,
            fromEpoch = _state.value.presenceFromEpochSeconds,
            toEpoch = _state.value.presenceToEpochSeconds,
        )
        observeRaidChanges()
        observeRaidTiming()
        // Seeded here rather than from an Android lifecycle callback, so the fetch also happens
        // on hosts that have no such callback. Runs last: the observers above must be live first.
        refresh(initial = true)
    }

    /**
     * Keeps the countdown honest while the screen stays open, and re-anchors the presence window
     * as time passes — a window clamped to `now` when the screen opened stops reaching the
     * present once the screen has been up for a while.
     */
    private fun observeRaidTiming() {
        timingJob?.cancel()
        timingJob = coroutineScope.launch {
            while (isActive) {
                val now = Clock.System.now()
                val current = _state.value.raid
                val timing = current.toTimingUi(stringProvider, now)
                _state.update {
                    it.copy(
                        formattedRaidDateTime = timing.dateLabel,
                        timeToRaidText = timing.timeToRaidText,
                        // "Next refresh in N min" has to count down with the clock, not only when
                        // a fetch happens to answer.
                        presenceCoverageLabel = it.coverageLabel(now),
                    )
                }
                reanchorPresenceWindowIfDrifted(now)
                delay(current.untilNextRaidMinuteTick(now))
            }
        }
    }

    /**
     * Restarts the presence collector once the clamped window has moved a whole bucket, which is
     * the granularity the samples and the timeline both use. Re-running it every minute would
     * churn the Room flow for bounds that round to the same hour.
     */
    private fun reanchorPresenceWindowIfDrifted(now: Instant) {
        val current = _state.value
        val values = current.raid.buildDetailValues(current.presenceWindowHours, now)
        if (values.presenceToEpochSeconds - current.presenceToEpochSeconds < SECONDS_PER_HOUR) return
        _state.update {
            it.copy(
                presenceWindowLabel = values.presenceWindowLabel,
                presenceFromEpochSeconds = values.presenceFromEpochSeconds,
                presenceToEpochSeconds = values.presenceToEpochSeconds,
            )
        }
        observePresence(
            steamIds = current.raid.steamIds,
            fromEpoch = values.presenceFromEpochSeconds,
            toEpoch = values.presenceToEpochSeconds,
        )
        refresh(initial = false)
    }

    fun onAction(action: RaidDetailAction) {
        when (action) {
            RaidDetailAction.OnEdit -> coroutineScope.launch {
                _uiEvent.send(UiEvent.Navigate(RaidForm(_state.value.raid)))
            }
            RaidDetailAction.OnDelete -> deleteRaid()
            RaidDetailAction.OnResume -> refresh(initial = !hasLoadedOnce)
            RaidDetailAction.OnRefresh -> refresh(initial = false, userInitiated = true)
            is RaidDetailAction.OnPresenceWindowSelected ->
                selectPresenceWindow(hours = action.hours)
        }
    }

    /**
     * Records the failure so the screen can say so once, and — only for a pull-to-refresh — raises
     * a snackbar. Connectivity and service-unavailable errors are excluded because the offline
     * banner already covers them, matching RaidSchedulerViewModel.
     */
    private suspend fun reportRefreshFailure(error: Throwable, userInitiated: Boolean) {
        // One refresh runs the user lookup and the presence fetch back to back, so a single
        // outage reaches here twice. The flag is idempotent; the snackbar is not, so it fires
        // only for the first failure of a given refresh.
        val alreadyReported = _state.value.hasPresenceError
        _state.update { it.copy(isRefreshing = false, hasPresenceError = true) }
        if (!userInitiated || alreadyReported) return
        if (error is ConnectivityException || error is ServiceUnavailableException) return
        snackbarController.sendEvent(
            SnackbarEvent(
                message = error.toUserMessage(stringProvider)
                    ?: stringProvider.get(SharedRes.strings.error_unknown),
                duration = Duration.SHORT,
            )
        )
    }

    private fun observeRaidChanges() {
        coroutineScope.launch {
            observeRaidsUseCase()
                .catch { e -> e.rethrowIfCancellation() }
                .collectLatest { raids ->
                    val updated = raids.firstOrNull { it.id == raidId } ?: return@collectLatest
                    val current = _state.value.raid
                    if (updated == current) return@collectLatest
                    val idsChanged = updated.steamIds != current.steamIds
                    val dateChanged = updated.dateTime != current.dateTime
                    val windowHours = _state.value.presenceWindowHours
                    val detailValues = updated.buildDetailValues(windowHours)
                    _state.update { state ->
                        state.copy(
                            raid = updated,
                            formattedRaidDateTime = detailValues.formattedRaidDateTime,
                            timeToRaidText = detailValues.timeToRaidText,
                            presenceWindowLabel = detailValues.presenceWindowLabel,
                            presenceFromEpochSeconds = detailValues.presenceFromEpochSeconds,
                            presenceToEpochSeconds = detailValues.presenceToEpochSeconds,
                            users = if (idsChanged) {
                                updated.steamIds.associateWith { id ->
                                    state.users[id] ?: SteamUserLookup.Loading
                                }.toImmutableMap()
                            } else state.users,
                            presence = if (idsChanged) {
                                state.presence.filterKeys { it in updated.steamIds }
                                    .toImmutableMap()
                            } else state.presence,
                        )
                    }
                    if (idsChanged || dateChanged) {
                        if (idsChanged) {
                            observeUsers(updated.steamIds)
                        }
                        observePresence(
                            updated.steamIds,
                            detailValues.presenceFromEpochSeconds,
                            detailValues.presenceToEpochSeconds,
                        )
                        refresh(initial = false)
                    }
                }
        }
    }

    private fun selectPresenceWindow(hours: Int) {
        if (_state.value.presenceWindowHours == hours) return
        val raid = _state.value.raid
        val detailValues = raid.buildDetailValues(hours)
        _state.update {
            it.copy(
                presenceWindowHours = hours,
                presenceWindowLabel = detailValues.presenceWindowLabel,
                presenceFromEpochSeconds = detailValues.presenceFromEpochSeconds,
                presenceToEpochSeconds = detailValues.presenceToEpochSeconds,
            )
        }
        observePresence(
            raid.steamIds,
            detailValues.presenceFromEpochSeconds,
            detailValues.presenceToEpochSeconds,
        )
        refresh(initial = false)
    }

    private fun observeUsers(steamIds: List<String>) {
        usersJob?.cancel()
        hasObservedUsers = steamIds.isEmpty()
        if (steamIds.isEmpty()) return
        usersJob = coroutineScope.launch {
            observeSteamUsersUseCase(steamIds)
                .catch { e -> e.rethrowIfCancellation() }
                .collect { cachedUsers ->
                    hasObservedUsers = true
                    val cached = cachedUsers.associateBy { it.steamId }
                    _state.update { state ->
                        val merged = steamIds.associateWith { id ->
                            cached[id]?.let { SteamUserLookup.Resolved(it) }
                                ?: state.users[id]
                                ?: SteamUserLookup.Loading
                        }.toImmutableMap()
                        state.copy(
                            // Offline the cache is the last word, so an id it does not hold is
                            // settled rather than left shimmering for a fetch that cannot run.
                            users = if (state.isConnected) merged else merged.settled(),
                            isInitialLoading = if (state.isConnected) {
                                state.isInitialLoading
                            } else {
                                false
                            },
                        )
                    }
                }
        }
    }

    private fun observePresence(steamIds: List<String>, fromEpoch: Long, toEpoch: Long) {
        presenceJob?.cancel()
        if (steamIds.isEmpty()) return
        presenceJob = coroutineScope.launch {
            steamIds.forEach { id ->
                launch {
                    observeSteamPresenceUseCase(id, fromEpoch, toEpoch)
                        .catch { e -> e.rethrowIfCancellation() }
                        .collect { entries ->
                            _state.update { state ->
                                state.copy(
                                    presence = state.presence.toPersistentMap()
                                        .putting(id, entries.toImmutableList())
                                )
                            }
                        }
                }
            }
        }
    }

    /**
     * @param userInitiated only a pull-to-refresh raises a snackbar. The other five callers fire on
     *   init, resume, window change, raid change and connectivity regain, so toasting on all of
     *   them would nag on every foreground while the backend is down.
     */
    private fun refresh(initial: Boolean, userInitiated: Boolean = false) {
        val current = _state.value
        val steamIds = current.raid.steamIds
        if (steamIds.isEmpty()) {
            _state.update { it.copy(isRefreshing = false, isInitialLoading = false) }
            return
        }
        if (!current.isConnected) {
            refreshJob?.cancel()
            _state.update {
                it.copy(
                    isRefreshing = false,
                    users = if (hasObservedUsers) it.users.settled() else it.users,
                    isInitialLoading = if (hasObservedUsers) false else it.isInitialLoading,
                )
            }
            return
        }
        refreshJob?.cancel()
        refreshJob = coroutineScope.launch {
            _state.update {
                if (initial) {
                    it.copy(isInitialLoading = true, hasPresenceError = false)
                } else {
                    it.copy(isRefreshing = true, hasPresenceError = false)
                }
            }
            when (val result = searchSteamUserUseCase(steamIds).first()) {
                is Result.Success -> {
                    val fetched = result.data.associateBy { it.steamId }
                    _state.update { state ->
                        state.copy(
                            users = steamIds.associateWith { id ->
                                // The lookup answered for every id it was given, so one missing
                                // from the response is a profile Steam does not have. A profile the
                                // cache already resolved survives — the omission does not un-know
                                // it — but a pending row is now settled either way.
                                fetched[id]?.let { SteamUserLookup.Resolved(it) }
                                    ?: state.users[id]?.takeIf { it is SteamUserLookup.Resolved }
                                    ?: SteamUserLookup.Unresolved
                            }.toImmutableMap(),
                        )
                    }
                }
                is Result.Error -> reportRefreshFailure(result.exception, userInitiated)
            }
            fetchSteamPresenceUseCase(
                steamIds = steamIds,
                fromEpochSeconds = current.presenceFromEpochSeconds,
                toEpochSeconds = current.presenceToEpochSeconds,
            )
                .catch { e ->
                    e.rethrowIfCancellation()
                    reportRefreshFailure(e, userInitiated)
                }
                .collectLatest { presenceResult ->
                    when (presenceResult) {
                        is Result.Success -> applyPresenceCoverage(presenceResult.data)
                        is Result.Error -> {
                            presenceResult.exception.rethrowIfCancellation()
                            reportRefreshFailure(presenceResult.exception, userInitiated)
                        }
                    }
                }
            hasLoadedOnce = true
            // Single place that guarantees nothing is left "in flight" once a refresh returns,
            // whichever of the two calls above failed.
            _state.update {
                it.copy(
                    isRefreshing = false,
                    isInitialLoading = false,
                    users = it.users.settled(),
                )
            }
        }
    }

    /**
     * Records what the backend said about its own coverage, so the screen can explain an empty
     * timeline instead of asserting that there is no activity.
     */
    private fun applyPresenceCoverage(result: SteamPresenceResult) {
        val now = Clock.System.now()
        _state.update { state ->
            val updated = state.copy(
                isPresenceStale = result.stale,
                isPresenceRefreshQueued = result.refreshQueued,
                presenceNextRefreshAtEpochSeconds = result.nextRefreshAt,
            )
            updated.copy(presenceCoverageLabel = updated.coverageLabel(now))
        }
    }

    /**
     * A queued refresh outranks staleness: the backend usually sets both, and "more is on the way"
     * is the more actionable half. `null` means it claims current coverage and the screen stays
     * quiet.
     */
    private fun RaidDetailState.coverageLabel(now: Instant): String? {
        if (isPresenceRefreshQueued) {
            val secondsUntilRefresh = presenceNextRefreshAtEpochSeconds
                ?.minus(now.epochSeconds)
                ?.takeIf { it > 0L }
                ?: return stringProvider.get(SharedRes.strings.presence_collecting)
            // Rounded up and floored at one minute: "in 0 min" reads as a promise already broken.
            val minutes = ((secondsUntilRefresh + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE)
                .coerceAtLeast(1L)
            return stringProvider.get(
                SharedRes.strings.presence_collecting_next_refresh,
                minutes.toInt(),
            )
        }
        return if (isPresenceStale) {
            stringProvider.get(SharedRes.strings.presence_data_stale)
        } else {
            null
        }
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()
        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                val wasDisconnected = !_state.value.isConnected && connected
                if (!connected) {
                    refreshJob?.cancel()
                }
                _state.update { state ->
                    if (connected) {
                        state.copy(isConnected = true)
                    } else {
                        state.copy(
                            isConnected = false,
                            isRefreshing = false,
                            users = if (hasObservedUsers) {
                                state.users.settled()
                            } else {
                                state.users
                            },
                            isInitialLoading = if (hasObservedUsers) {
                                false
                            } else {
                                state.isInitialLoading
                            },
                        )
                    }
                }
                if (wasDisconnected) {
                    refresh(initial = false)
                }
            }
            .launchIn(coroutineScope)
    }

    private fun deleteRaid() {
        coroutineScope.launch {
            _state.update { it.copy(isDeleting = true) }
            val raid = _state.value.raid
            runCatching {
                alarmScheduler.cancel(raid)
                deleteRaidUseCase(raid.id).collectLatest { result ->
                    if (result is Result.Error) throw result.exception
                }
                _uiEvent.send(UiEvent.NavigateUp)
            }.onFailure { e ->
                e.rethrowIfCancellation()
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = e.toUserMessage(stringProvider)
                            ?: stringProvider.get(SharedRes.strings.error_unknown),
                        duration = Duration.SHORT,
                    )
                )
                _state.update { it.copy(isDeleting = false) }
            }
        }
    }

    companion object {
        const val DEFAULT_PRESENCE_WINDOW_HOURS: Int = 24
        private const val SECONDS_PER_HOUR: Long = 3600L
        private const val SECONDS_PER_MINUTE: Long = 60L
    }

    private fun Raid.toDetailState(windowHours: Int): RaidDetailState {
        val detailValues = buildDetailValues(windowHours)
        return RaidDetailState(
            raid = this,
            formattedRaidDateTime = detailValues.formattedRaidDateTime,
            timeToRaidText = detailValues.timeToRaidText,
            users = steamIds.associateWith { SteamUserLookup.Loading }.toImmutableMap(),
            presenceWindowHours = windowHours,
            presenceWindowLabel = detailValues.presenceWindowLabel,
            presenceFromEpochSeconds = detailValues.presenceFromEpochSeconds,
            presenceToEpochSeconds = detailValues.presenceToEpochSeconds,
        )
    }

    private fun Raid.buildDetailValues(
        windowHours: Int,
        now: Instant = Clock.System.now(),
    ): RaidDetailValues {
        // Date label and countdown share the one formatter the scheduler list uses.
        val timing = toTimingUi(stringProvider, now)
        val raidIsInFuture = toEpoch(now) < rawEpoch()
        return RaidDetailValues(
            formattedRaidDateTime = timing.dateLabel,
            timeToRaidText = timing.timeToRaidText,
            presenceWindowLabel = stringProvider.get(
                if (raidIsInFuture) {
                    SharedRes.strings.presence_last_hours_now
                } else {
                    SharedRes.strings.presence_last_hours
                },
                windowHours,
            ),
            presenceFromEpochSeconds = fromEpoch(now, windowHours),
            presenceToEpochSeconds = toEpoch(now),
        )
    }
}

/**
 * Collapses anything still marked in-flight. Called wherever a lookup can no longer produce a
 * result, so [SteamUserLookup.Loading] — and with it the shimmer — only ever means "in flight".
 * Returns the same instance when nothing is in flight, so callers on the settled path emit a
 * state whose [RaidDetailState.users] compares equal by reference.
 */
private fun ImmutableMap<String, SteamUserLookup>.settled(): ImmutableMap<String, SteamUserLookup> {
    if (values.none { it is SteamUserLookup.Loading }) return this
    return mapValues { (_, lookup) ->
        if (lookup is SteamUserLookup.Loading) SteamUserLookup.Unresolved else lookup
    }.toImmutableMap()
}

@OptIn(ExperimentalTime::class)
private fun Raid.rawEpoch(): Long =
    this.dateTime.toInstant(TimeZone.currentSystemDefault()).epochSeconds

/**
 * Upper bound of the presence window, clamped to [now].
 *
 * Samples are only ever written for hours that have happened, so an unclamped future raid asks
 * for a window that cannot contain a single row and the timeline reads as "no data collected"
 * when it is really "that time has not arrived". For a past raid this is a no-op.
 */
@OptIn(ExperimentalTime::class)
private fun Raid.toEpoch(now: Instant): Long =
    minOf(rawEpoch(), now.epochSeconds)

@OptIn(ExperimentalTime::class)
private fun Raid.fromEpoch(now: Instant, windowHours: Int): Long =
    toEpoch(now) - windowHours * 3600L

private data class RaidDetailValues(
    val formattedRaidDateTime: String,
    val timeToRaidText: String,
    val presenceWindowLabel: String,
    val presenceFromEpochSeconds: Long,
    val presenceToEpochSeconds: Long,
)
