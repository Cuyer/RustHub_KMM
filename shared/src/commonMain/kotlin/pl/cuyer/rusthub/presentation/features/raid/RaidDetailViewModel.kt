package pl.cuyer.rusthub.presentation.features.raid

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.RecordSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.SteamPresenceScheduler
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class RaidDetailViewModel(
    raid: Raid,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val observeSteamPresenceUseCase: ObserveSteamPresenceUseCase,
    private val recordSteamPresenceUseCase: RecordSteamPresenceUseCase,
    private val deleteRaidUseCase: DeleteRaidUseCase,
    private val observeRaidsUseCase: ObserveRaidsUseCase,
    private val alarmScheduler: AlarmScheduler,
    steamPresenceScheduler: SteamPresenceScheduler,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val raidId = raid.id

    private val _state = MutableStateFlow(
        RaidDetailState(
            raid = raid,
            users = raid.steamIds.associateWith { null },
            presenceWindowHours = DEFAULT_PRESENCE_WINDOW_HOURS,
            presenceFromEpochSeconds = raid.fromEpoch(DEFAULT_PRESENCE_WINDOW_HOURS),
            presenceToEpochSeconds = raid.toEpoch(),
        )
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var refreshJob: Job? = null
    private var presenceJob: Job? = null

    init {
        observePresence(
            steamIds = raid.steamIds,
            fromEpoch = raid.fromEpoch(DEFAULT_PRESENCE_WINDOW_HOURS),
            toEpoch = raid.toEpoch(),
        )
        steamPresenceScheduler.startNow()
        observeRaidChanges()
    }

    fun onAction(action: RaidDetailAction) {
        when (action) {
            RaidDetailAction.OnEdit -> coroutineScope.launch {
                _uiEvent.send(UiEvent.Navigate(RaidForm(_state.value.raid)))
            }
            RaidDetailAction.OnDelete -> deleteRaid()
            is RaidDetailAction.OnRefresh -> refresh(initial = action.initial)
            is RaidDetailAction.OnPresenceWindowSelected ->
                selectPresenceWindow(hours = action.hours)
        }
    }

    private fun observeRaidChanges() {
        coroutineScope.launch {
            observeRaidsUseCase()
                .catch { /* logged by data source */ }
                .collectLatest { raids ->
                    val updated = raids.firstOrNull { it.id == raidId } ?: return@collectLatest
                    val current = _state.value.raid
                    if (updated == current) return@collectLatest
                    val idsChanged = updated.steamIds != current.steamIds
                    val dateChanged = updated.dateTime != current.dateTime
                    val windowHours = _state.value.presenceWindowHours
                    val from = updated.fromEpoch(windowHours)
                    val to = updated.toEpoch()
                    _state.update { state ->
                        state.copy(
                            raid = updated,
                            presenceFromEpochSeconds = from,
                            presenceToEpochSeconds = to,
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
                        observePresence(updated.steamIds, from, to)
                        refresh(initial = false)
                    }
                }
        }
    }

    private fun selectPresenceWindow(hours: Int) {
        if (_state.value.presenceWindowHours == hours) return
        val raid = _state.value.raid
        val from = raid.fromEpoch(hours)
        val to = raid.toEpoch()
        _state.update {
            it.copy(
                presenceWindowHours = hours,
                presenceFromEpochSeconds = from,
                presenceToEpochSeconds = to,
                presence = emptyMap(),
            )
        }
        observePresence(raid.steamIds, from, to)
    }

    private fun observePresence(steamIds: List<String>, fromEpoch: Long, toEpoch: Long) {
        presenceJob?.cancel()
        if (steamIds.isEmpty()) return
        presenceJob = coroutineScope.launch {
            steamIds.forEach { id ->
                launch {
                    observeSteamPresenceUseCase(id, fromEpoch, toEpoch)
                        .catch { /* logged by data source */ }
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
                            isRefreshing = false,
                            isInitialLoading = false,
                        )
                    }
                    runCatching {
                        recordSteamPresenceUseCase(
                            users = result.data,
                            recordedAtEpochSeconds = Clock.System.now().epochSeconds,
                        )
                    }
                }
                is Result.Error -> _state.update {
                    it.copy(isRefreshing = false, isInitialLoading = false)
                }
            }
        }
    }

    private fun deleteRaid() {
        coroutineScope.launch {
            _state.update { it.copy(isDeleting = true) }
            val raid = _state.value.raid
            runCatching {
                alarmScheduler.cancel(raid)
                deleteRaidUseCase(raid.id).collectLatest { result ->
                    ensureActive()
                    if (result is Result.Error) throw result.exception
                }
                _uiEvent.send(UiEvent.NavigateUp)
            }.onFailure { e ->
                val cause = (e as? CancellationException)?.cause ?: e
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = cause.toUserMessage(stringProvider)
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
    }
}

@OptIn(ExperimentalTime::class)
private fun Raid.toEpoch(): Long =
    this.dateTime.toInstant(TimeZone.currentSystemDefault()).epochSeconds

@OptIn(ExperimentalTime::class)
private fun Raid.fromEpoch(windowHours: Int): Long =
    toEpoch() - windowHours * 3600L




