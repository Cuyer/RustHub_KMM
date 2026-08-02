package pl.cuyer.rusthub.presentation.features.raid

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
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Raid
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
            RaidDetailAction.OnRefresh -> refresh(initial = false)
            is RaidDetailAction.OnPresenceWindowSelected ->
                selectPresenceWindow(hours = action.hours)
        }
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
                                val kept = state.users.filterKeys { it in updated.steamIds }
                                val missing = updated.steamIds
                                    .filterNot { it in kept.keys }
                                    .associateWith { null }
                                kept + missing
                            } else state.users,
                            presence = if (idsChanged) {
                                state.presence.filterKeys { it in updated.steamIds }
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
                        val current = state.users.filterKeys { it in steamIds }
                        val fallback = steamIds
                            .filter { it !in current.keys && it !in cached.keys }
                            .associateWith { null }
                        state.copy(
                            users = current + cached + fallback,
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
                                state.copy(presence = state.presence + (id to entries))
                            }
                        }
                }
            }
        }
    }

    private fun refresh(initial: Boolean) {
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
                    isInitialLoading = if (hasObservedUsers) false else it.isInitialLoading,
                )
            }
            return
        }
        refreshJob?.cancel()
        refreshJob = coroutineScope.launch {
            if (initial) {
                _state.update { it.copy(isInitialLoading = true) }
            } else {
                _state.update { it.copy(isRefreshing = true) }
            }
            when (val result = searchSteamUserUseCase(steamIds).first()) {
                is Result.Success -> {
                    val fetched = result.data.associateBy { it.steamId }
                    val fallback = steamIds
                        .filter { it !in fetched.keys }
                        .associateWith { null }
                    _state.update { state ->
                        state.copy(
                            users = state.users.filterKeys { it in steamIds } + fetched + fallback,
                        )
                    }
                }
                is Result.Error -> _state.update {
                    it.copy(isRefreshing = false)
                }
            }
            fetchSteamPresenceUseCase(
                steamIds = steamIds,
                fromEpochSeconds = current.presenceFromEpochSeconds,
                toEpochSeconds = current.presenceToEpochSeconds,
            )
                .catch { e -> e.rethrowIfCancellation() }
                .collectLatest { presenceResult ->
                    if (presenceResult is Result.Error) {
                        presenceResult.exception.rethrowIfCancellation()
                    }
                }
            hasLoadedOnce = true
            _state.update { it.copy(isRefreshing = false, isInitialLoading = false) }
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
    }

    private fun Raid.toDetailState(windowHours: Int): RaidDetailState {
        val detailValues = buildDetailValues(windowHours)
        return RaidDetailState(
            raid = this,
            formattedRaidDateTime = detailValues.formattedRaidDateTime,
            timeToRaidText = detailValues.timeToRaidText,
            users = steamIds.associateWith { null },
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
