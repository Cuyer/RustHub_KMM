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
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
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
    private val alarmScheduler: AlarmScheduler,
    steamPresenceScheduler: SteamPresenceScheduler,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val presenceWindowHours = PRESENCE_WINDOW_HOURS
    private val raidEpochSeconds = raid.epochSeconds()
    private val fromEpoch = raidEpochSeconds - presenceWindowHours * 3600L
    private val toEpoch = raidEpochSeconds

    private val _state = MutableStateFlow(
        RaidDetailState(
            raid = raid,
            users = raid.steamIds.associateWith { null },
            presenceWindowHours = presenceWindowHours,
            presenceFromEpochSeconds = fromEpoch,
            presenceToEpochSeconds = toEpoch,
        )
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var refreshJob: Job? = null

    init {
        observePresence()
        refresh(initial = true)
        steamPresenceScheduler.startNow()
    }

    fun onAction(action: RaidDetailAction) {
        when (action) {
            RaidDetailAction.OnEdit -> coroutineScope.launch {
                _uiEvent.send(UiEvent.Navigate(RaidForm(_state.value.raid)))
            }
            RaidDetailAction.OnDelete -> deleteRaid()
            RaidDetailAction.OnRefresh -> refresh(initial = false)
        }
    }

    private fun observePresence() {
        val steamIds = _state.value.raid.steamIds
        if (steamIds.isEmpty()) return
        steamIds.forEach { id ->
            observeSteamPresenceUseCase(id, fromEpoch, toEpoch)
                .onEach { entries ->
                    _state.update { state ->
                        state.copy(presence = state.presence + (id to entries))
                    }
                }
                .catch { /* logged by data source */ }
                .launchIn(coroutineScope)
        }
    }

    private fun refresh(initial: Boolean) {
        val steamIds = _state.value.raid.steamIds
        if (steamIds.isEmpty()) {
            _state.update { it.copy(isRefreshing = false) }
            return
        }
        refreshJob?.cancel()
        refreshJob = coroutineScope.launch {
            if (!initial) {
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
                            users = state.users + fetched + fallback,
                            isRefreshing = false,
                        )
                    }
                    runCatching {
                        recordSteamPresenceUseCase(
                            users = result.data,
                            recordedAtEpochSeconds = Clock.System.now().epochSeconds,
                        )
                    }
                }
                is Result.Error -> _state.update { it.copy(isRefreshing = false) }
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
        const val PRESENCE_WINDOW_HOURS: Int = 24
    }
}

@OptIn(ExperimentalTime::class)
private fun Raid.epochSeconds(): Long {
    val instant = this.dateTime.toInstant(TimeZone.currentSystemDefault())
    return instant.epochSeconds
}





