package pl.cuyer.rusthub.presentation.features.raid

import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.anonymous_raid_notifications_pro_only
import pl.cuyer.rusthub.anonymous_raids_free_limit_reached
import pl.cuyer.rusthub.create_new_account
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.exact_alarm_permission_required
import pl.cuyer.rusthub.raid_date_in_past
import pl.cuyer.rusthub.raid_monitoring_notification_permission_required
import pl.cuyer.rusthub.raid_notification_permission_required
import pl.cuyer.rusthub.raid_notifications_pro_only
import pl.cuyer.rusthub.raid_player_selection_limit
import pl.cuyer.rusthub.raid_players_added_count
import pl.cuyer.rusthub.raid_players_added_partial
import pl.cuyer.rusthub.raid_players_not_resolved
import pl.cuyer.rusthub.raids_free_limit_reached
import pl.cuyer.rusthub.resend
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.subscription
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.RaidLimitException
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.ServerListLocalizedStrings
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterAvailability
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterReason
import pl.cuyer.rusthub.domain.model.SteamPlayerSearchStatus
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.model.toServerListItemUi
import pl.cuyer.rusthub.domain.usecase.CreateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import pl.cuyer.rusthub.domain.usecase.GetServerPlayersUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
import pl.cuyer.rusthub.domain.usecase.SearchRaidServersUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.domain.usecase.UpdateRaidUseCase
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarType
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.NotificationPermissionResult
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.formatLocalDateTime
import pl.cuyer.rusthub.util.resolveNotificationPermission
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class RaidFormViewModel(
    raid: Raid?,
    private val createRaidUseCase: CreateRaidUseCase,
    private val updateRaidUseCase: UpdateRaidUseCase,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val searchRaidServersUseCase: SearchRaidServersUseCase,
    private val getServerPlayersUseCase: GetServerPlayersUseCase,
    private val alarmScheduler: AlarmScheduler,
    private val permissionsController: PermissionsController,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val getProStatusUseCase: GetProStatusUseCase,
    private val observeRaidsUseCase: ObserveRaidsUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val analytics: AppAnalytics,
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
) : BaseViewModel() {

    /**
     * Server-reported ceiling, defaulting until the first fetch. The API
     * enforces this too, so a stale value here only costs a round trip.
     */
    private var raidLimit: Int = FreeTierLimits.RAIDS

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    /**
     * Existing raids keep their stored moment even when it has already passed, so the user can
     * still fix it. New raids default to the next full hour, which is always ahead of now.
     */
    private val initialDateTime = raid?.dateTime ?: defaultRaidDateTime()

    /** Set once the user commits a date, so the time step knows which day it is completing. */
    private var pendingDate: LocalDate? = null

    private val _state = MutableStateFlow(
        RaidFormState(
            id = raid?.id,
            name = raid?.name.orEmpty(),
            steamIds = raid?.steamIds?.toImmutableList() ?: persistentListOf(),
            description = raid?.description.orEmpty(),
            isPrefetchingUsers = raid?.steamIds?.isNotEmpty() == true,
            raidStartReminderEnabled = raid?.raidStartReminderEnabled == true,
            presenceOfflineToOnlineEnabled = raid?.presenceOfflineToOnlineEnabled == true,
            presenceOnlineToOfflineEnabled = raid?.presenceOnlineToOfflineEnabled == true,
        ).withDateTime(initialDateTime)
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    /**
     * Every state write goes through here so the lists the picker renders are always recomputed
     * from their sources. Keeps the derivation out of the composables. Writes that leave all
     * four picker sources untouched — name/description keystrokes, date and time picks,
     * notification toggles — skip the recompute: the derived lists carried over by `copy` are
     * still correct, and re-deriving them re-filtered the full server roster on every keystroke.
     */
    private inline fun updateState(block: (RaidFormState) -> RaidFormState) {
        _state.update { previous ->
            val updated = block(previous)
            if (updated.pickerSourcesUnchanged(previous)) {
                updated
            } else {
                updated.withDerivedPickerLists()
            }
        }
    }

    private fun RaidFormState.pickerSourcesUnchanged(previous: RaidFormState): Boolean =
        serverPlayerFilter == previous.serverPlayerFilter &&
            serverPlayers === previous.serverPlayers &&
            foundUsers === previous.foundUsers &&
            selectedFoundUsers === previous.selectedFoundUsers

    private fun RaidFormState.withDerivedPickerLists(): RaidFormState {
        val filter = serverPlayerFilter.trim()
        val visiblePlayers = if (filter.isEmpty()) {
            serverPlayers
        } else {
            serverPlayers.filter { player ->
                player.displayName.contains(filter, ignoreCase = true) ||
                    player.steamId?.contains(filter, ignoreCase = true) == true
            }
        }
        // Keep a selected profile on screen even after it drops out of the latest result set.
        val visibleUsers = (
            foundUsers + selectedFoundUsers.values.filter { selected ->
                foundUsers.none { found -> found.steamId == selected.steamId }
            }
            ).distinctBy(SteamUser::steamId)
        return copy(
            visibleServerPlayers = visiblePlayers.toImmutableList(),
            visibleFoundUsers = visibleUsers.toImmutableList(),
        )
    }

    private var saveJob: Job? = null
    private var prefetchJob: Job? = null
    private var subscriptionJob: Job? = null
    private var refreshUserJob: Job? = null
    private var userJob: Job? = null
    private var manualSearchJob: Job? = null
    private var serverSearchJob: Job? = null
    private var serverPlayersJob: Job? = null
    private var addServerPlayersJob: Job? = null
    private var existingRaidCount: Int = 0
    private var currentUser: User? = null

    init {
        getUserPreferencesUseCase()
            .map { it.limits.raids }
            .distinctUntilChanged()
            .onEach { limit ->
                raidLimit = limit
                updateState { it.copy(raidLimit = limit) }
            }
            .launchIn(coroutineScope)
        if (_state.value.steamIds.isNotEmpty()) {
            prefetchKnownUsers(_state.value.steamIds)
        }
        observeUser()
        observeProStatus()
        observeRaidsCount()
    }

    /**
     * PRO comes from the backend flag on the local user row, never from the
     * RevenueCat entitlement stream. RevenueCat is only the sync signal that
     * tells the backend a purchase happened; the server is the side that
     * grants, revokes, and enforces the same limits on every raid call.
     *
     * Fail-open is preserved: an unresolved verdict ([ProStatus.UNKNOWN], i.e.
     * no user row to read) leaves the PRO toggles enabled, so a transient gap
     * never locks a paying user out of what they bought.
     */
    private fun observeProStatus() {
        subscriptionJob?.cancel()
        subscriptionJob = getProStatusUseCase()
            .catch { e ->
                e.rethrowIfCancellation()
                applyProStatus(ProStatus.UNKNOWN)
            }
            .onEach(::applyProStatus)
            .launchIn(coroutineScope)
    }

    private fun applyProStatus(status: ProStatus) {
        val isPro = status.grantsProFeatures
        updateState { state ->
            state.copy(
                isPro = isPro,
                subscriptionKnown = status.isResolved,
                raidStartReminderEnabled =
                    state.raidStartReminderEnabled && isPro,
                presenceOfflineToOnlineEnabled =
                    state.presenceOfflineToOnlineEnabled && isPro,
                presenceOnlineToOfflineEnabled =
                    state.presenceOnlineToOfflineEnabled && isPro,
            )
        }
    }

    private fun refreshUser() {
        refreshUserJob?.cancel()
        refreshUserJob = coroutineScope.launch {
            refreshUserUseCase()
                .catch { e -> e.rethrowIfCancellation() }
                .collectLatest { }
        }
    }

    private fun observeUser() {
        userJob?.cancel()
        userJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { user -> currentUser = user }
            .launchIn(coroutineScope)
    }

    private fun observeRaidsCount() {
        coroutineScope.launch {
            observeRaidsUseCase().collect { raids ->
                existingRaidCount = raids.size
            }
        }
    }

    fun onAction(action: RaidFormAction) {
        when (action) {
            is RaidFormAction.OnNameChange -> updateState { it.copy(name = action.value, nameError = false) }
            RaidFormAction.OnDateTimeFieldClick -> openDatePicker()
            is RaidFormAction.OnDatePicked -> onDatePicked(action.utcMillis)
            is RaidFormAction.OnTimePicked -> onTimePicked(action.hour, action.minute)
            RaidFormAction.OnDismissDateTimePicker -> dismissDateTimePicker()
            RaidFormAction.OnAddPlayersClick -> updateState {
                it.copy(searchDialogVisible = true)
            }
            is RaidFormAction.OnSearchQueryChange -> onManualSearchQueryChange(action.value)
            RaidFormAction.OnSearchUser -> searchUser()
            is RaidFormAction.OnToggleFoundUser -> toggleFoundUser(action.id)
            RaidFormAction.OnAddFoundUsers -> addFoundUsers()
            is RaidFormAction.OnPlayerPickerModeChange -> changePlayerPickerMode(action.mode)
            is RaidFormAction.OnServerSearchQueryChange -> onServerSearchQueryChange(action.value)
            RaidFormAction.OnSearchServers -> searchServersImmediately()
            is RaidFormAction.OnServerSelected -> selectServer(action.id)
            RaidFormAction.OnChangeServer -> changeServer()
            RaidFormAction.OnRetryServerRoster ->
                loadServerRoster(_state.value.selectedServer?.id ?: return)
            is RaidFormAction.OnServerPlayerFilterChange -> onServerPlayerFilterChange(action.value)
            is RaidFormAction.OnToggleServerPlayer -> toggleServerPlayer(action.sourcePlayerId)
            RaidFormAction.OnAddServerPlayers -> addServerPlayers()
            RaidFormAction.OnDismissSearch -> dismissPlayerPicker()
            is RaidFormAction.OnRemoveSteamId -> updateState { state ->
                state.copy(steamIds = state.steamIds.filterNot { it == action.id }.toImmutableList())
            }
            is RaidFormAction.OnDescriptionChange -> updateState { it.copy(description = action.value) }
            is RaidFormAction.OnToggleRaidStartReminder -> onToggleRaidStartReminder(action.enabled)
            is RaidFormAction.OnTogglePresenceOfflineToOnline ->
                onTogglePresenceOfflineToOnline(action.enabled)
            is RaidFormAction.OnTogglePresenceOnlineToOffline ->
                onTogglePresenceOnlineToOffline(action.enabled)
            // Pulls `/me`; the PRO flow is derived from the row it writes,
            // so it reacts on its own without a second read here.
            RaidFormAction.OnResume -> refreshUser()
            RaidFormAction.OnUpgradeClick -> navigateToUpgrade()
            RaidFormAction.OnSave -> saveRaid()
        }
    }

    /**
     * Next full hour. `now + 1h` truncated to `:00` normally lands 1-60 minutes ahead; across a
     * DST fall-back the truncation can still land behind now, so the result is verified.
     */
    private fun defaultRaidDateTime(): LocalDateTime {
        val zone = TimeZone.currentSystemDefault()
        var candidate = (Clock.System.now() + 1.hours)
            .toLocalDateTime(zone)
            .let { future -> future.date.atTime(future.hour, 0) }
        var extraHours = 1
        while (candidate.isInPast() && extraHours <= MAX_DEFAULT_HOUR_SHIFT) {
            candidate = (Clock.System.now() + (1 + extraHours).hours)
                .toLocalDateTime(zone)
                .let { future -> future.date.atTime(future.hour, 0) }
            extraHours++
        }
        return candidate
    }

    private fun LocalDate.toUtcMillis(): Long =
        atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    private fun today(): LocalDate =
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    private fun LocalDateTime.isInPast(): Boolean =
        toInstant(TimeZone.currentSystemDefault()) <= Clock.System.now()

    /**
     * Single place that turns a chosen moment into everything the form renders: the machine
     * value, the localized label, the picker seeds and the validation flag.
     */
    private fun RaidFormState.withDateTime(value: LocalDateTime): RaidFormState = copy(
        dateTime = "${value.date} ${value.time.toString().substring(0, 5)}",
        formattedDateTime = formatLocalDateTime(value),
        dateTimeError = if (value.isInPast()) RaidDateTimeError.IN_PAST else null,
        datePickerInitialUtcMillis = value.date.toUtcMillis(),
        minSelectableDateUtcMillis = today().toUtcMillis(),
        timePickerInitialHour = value.hour,
        timePickerInitialMinute = value.minute,
    )

    private fun currentDateTimeOrNull(): LocalDateTime? =
        try {
            LocalDateTime.parse(_state.value.dateTime.replace(' ', 'T'))
        } catch (_: Exception) {
            null
        }

    private fun openDatePicker() {
        val current = currentDateTimeOrNull() ?: defaultRaidDateTime()
        pendingDate = null
        updateState {
            it.withDateTime(current).copy(datePickerVisible = true, timePickerVisible = false)
        }
    }

    private fun onDatePicked(utcMillis: Long) {
        val date = Instant.fromEpochMilliseconds(utcMillis)
            .toLocalDateTime(TimeZone.UTC)
            .date
        pendingDate = date
        updateState { it.copy(datePickerVisible = false, timePickerVisible = true) }
    }

    private fun onTimePicked(hour: Int, minute: Int) {
        val date = pendingDate ?: currentDateTimeOrNull()?.date ?: today()
        pendingDate = null
        updateState {
            it.withDateTime(date.atTime(hour, minute))
                .copy(datePickerVisible = false, timePickerVisible = false)
        }
    }

    private fun dismissDateTimePicker() {
        pendingDate = null
        updateState { it.copy(datePickerVisible = false, timePickerVisible = false) }
    }

    private fun onToggleRaidStartReminder(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            updateState { it.copy(raidStartReminderEnabled = false) }
            return
        }
        requestNotificationPermission {
            if (!requestExactAlarmPermissionIfNeeded(
                    SharedRes.strings.exact_alarm_permission_required
                )
            ) return@requestNotificationPermission
            updateState { it.copy(raidStartReminderEnabled = true) }
        }
    }

    private fun onTogglePresenceOfflineToOnline(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            updateState { it.copy(presenceOfflineToOnlineEnabled = false) }
            return
        }
        requestNotificationPermission {
            updateState { it.copy(presenceOfflineToOnlineEnabled = true) }
        }
    }

    private fun onTogglePresenceOnlineToOffline(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            updateState { it.copy(presenceOnlineToOfflineEnabled = false) }
            return
        }
        requestNotificationPermission {
            updateState { it.copy(presenceOnlineToOfflineEnabled = true) }
        }
    }

    private suspend fun requestExactAlarmPermissionIfNeeded(messageRes: StringResource): Boolean {
        if (alarmScheduler.canScheduleExactAlarms()) return true
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(messageRes),
                action = SnackbarAction(
                    name = stringProvider.get(SharedRes.strings.settings),
                    action = alarmScheduler::requestExactAlarmPermission,
                ),
                duration = Duration.INDEFINITE,
                type = SnackbarType.LongText,
            )
        )
        return false
    }

    private fun requestNotificationPermission(onGranted: suspend () -> Unit) {
        coroutineScope.launch {
            when (permissionsController.resolveNotificationPermission()) {
                NotificationPermissionResult.GRANTED -> onGranted()
                NotificationPermissionResult.DENIED_ALWAYS ->
                    permissionsController.openAppSettings()

                NotificationPermissionResult.DENIED ->
                    showRaidNotificationPermissionSnackbar()
            }
        }
    }

    private suspend fun showRaidNotificationPermissionSnackbar() {
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(
                    SharedRes.strings.raid_notification_permission_required
                ),
                duration = Duration.SHORT,
            )
        )
    }

    private suspend fun shouldShowPresenceAlertNotificationSettings(): Boolean {
        return permissionsController.resolveNotificationPermission() !=
            NotificationPermissionResult.GRANTED
    }

    private suspend fun showPresenceAlertNotificationSettingsSnackbar() {
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(
                    SharedRes.strings.raid_monitoring_notification_permission_required
                ),
                action = SnackbarAction(
                    name = stringProvider.get(SharedRes.strings.settings),
                    action = permissionsController::openAppSettings,
                ),
                duration = Duration.LONG,
                type = SnackbarType.LongText,
            )
        )
    }

    private fun showRaidNotificationsProOnlySnackbar() {
        coroutineScope.launch {
            val user = currentUser ?: getUserUseCase().first()
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = raidNotificationsProOnlyMessage(user),
                    action = entitlementSnackbarAction(user),
                    duration = Duration.LONG,
                )
            )
        }
    }

    private fun navigateToUpgrade() {
        coroutineScope.launch {
            val user = currentUser ?: getUserUseCase().first()
            when {
                user == null -> return@launch
                user.provider.isAnonymous -> {
                    _uiEvent.send(UiEvent.Navigate(UpgradeAccount(RaidForm())))
                }
                requiresEmailConfirmation(user) -> {
                    _uiEvent.send(UiEvent.Navigate(ConfirmEmail(source = RaidForm())))
                }
                else -> {
                    _uiEvent.send(UiEvent.Navigate(Subscription(source = RaidForm())))
                }
            }
        }
    }

    private fun raidNotificationsProOnlyMessage(user: User?): String {
        return if (user?.provider?.isAnonymous == true) {
            stringProvider.get(SharedRes.strings.anonymous_raid_notifications_pro_only)
        } else {
            stringProvider.get(SharedRes.strings.raid_notifications_pro_only)
        }
    }

    private fun showRaidLimitSnackbar() {
        coroutineScope.launch {
            val user = currentUser ?: getUserUseCase().first()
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
            navigateToUpgrade()
        }
    }

    private fun entitlementActionLabel(user: User): String {
        return when {
            user.provider.isAnonymous -> stringProvider.get(SharedRes.strings.create_new_account)
            requiresEmailConfirmation(user) -> stringProvider.get(SharedRes.strings.resend)
            else -> stringProvider.get(SharedRes.strings.subscription)
        }
    }

    private fun requiresEmailConfirmation(user: User): Boolean {
        return user.provider.isPasswordBased && !user.emailConfirmed
    }

    private fun prefetchKnownUsers(ids: List<String>) {
        prefetchJob?.cancel()
        prefetchJob = coroutineScope.launch {
            updateState { it.copy(isPrefetchingUsers = true) }
            try {
                when (val result = searchSteamUserUseCase(ids).first()) {
                    is Result.Success -> updateState { state ->
                        state.copy(
                            knownUsers = (state.knownUsers + result.data.associateBy { it.steamId }).toImmutableMap(),
                        )
                    }
                    is Result.Error -> Unit
                }
            } finally {
                updateState { it.copy(isPrefetchingUsers = false) }
            }
        }
    }

    private fun changePlayerPickerMode(mode: RaidPlayerPickerMode) {
        if (_state.value.isAddingServerPlayers) return
        updateState { state ->
            if (state.playerPickerMode == mode) {
                state
            } else {
                state.copy(
                    playerPickerMode = mode,
                    selectedFoundIds = persistentSetOf(),
                    selectedFoundUsers = persistentMapOf(),
                    selectedServerPlayerIds = persistentSetOf(),
                )
            }
        }
    }

    private fun toggleFoundUser(steamId: String) {
        val current = _state.value
        val user = current.foundUsers.firstOrNull { it.steamId == steamId }
            ?: current.selectedFoundUsers[steamId]
            ?: return
        if (steamId in current.steamIds) return
        if (steamId in current.selectedFoundIds) {
            updateState {
                it.copy(
                    selectedFoundIds = (it.selectedFoundIds - steamId).toImmutableSet(),
                    selectedFoundUsers = (it.selectedFoundUsers - steamId).toImmutableMap(),
                )
            }
            return
        }
        if (current.selectedFoundIds.size >= MAX_PLAYERS_PER_ADD) {
            coroutineScope.launch {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.raid_player_selection_limit,
                            MAX_PLAYERS_PER_ADD,
                        ),
                        duration = Duration.SHORT,
                    )
                )
            }
            return
        }
        updateState {
            it.copy(
                selectedFoundIds = (it.selectedFoundIds + steamId).toImmutableSet(),
                selectedFoundUsers = (it.selectedFoundUsers + (steamId to user)).toImmutableMap(),
            )
        }
    }

    private fun onManualSearchQueryChange(value: String) {
        manualSearchJob?.cancel()
        updateState {
            it.copy(
                searchQuery = value,
                searchLoading = false,
                foundUsers = persistentListOf(),
                searchNotFound = false,
                searchAmbiguous = false,
                searchUnavailable = false,
                searchError = false,
            )
        }
    }

    private fun onServerSearchQueryChange(value: String) {
        serverSearchJob?.cancel()
        val query = value.trim()
        val tooShort = query.length < MIN_SERVER_SEARCH_LENGTH
        updateState {
            it.copy(
                serverSearchQuery = value,
                serverSearchLoading = false,
                // Hold the previous hits until replacements arrive, so the list doesn't
                // blank out between keystrokes.
                serverSearchResults = if (tooShort) persistentListOf() else it.serverSearchResults,
                serverSearchNotFound = false,
                serverSearchError = false,
            )
        }
        if (tooShort) return
        serverSearchJob = coroutineScope.launch {
            delay(SERVER_SEARCH_DEBOUNCE_MS)
            performServerSearch(query)
        }
    }

    private fun searchServersImmediately() {
        serverSearchJob?.cancel()
        val query = _state.value.serverSearchQuery.trim()
        if (query.length < MIN_SERVER_SEARCH_LENGTH) {
            updateState {
                it.copy(
                    serverSearchLoading = false,
                    serverSearchResults = persistentListOf(),
                    serverSearchNotFound = false,
                    serverSearchError = false,
                )
            }
            return
        }
        serverSearchJob = coroutineScope.launch {
            performServerSearch(query)
        }
    }

    private suspend fun performServerSearch(query: String) {
        if (_state.value.serverSearchQuery.trim() != query) return
        updateState {
            it.copy(
                serverSearchLoading = true,
                serverSearchNotFound = false,
                serverSearchError = false,
            )
        }
        try {
            when (val result = searchRaidServersUseCase(query).first()) {
                is Result.Success -> {
                    val serverListStrings = ServerListLocalizedStrings(stringProvider)
                    val servers = result.data
                        .map { it.toServerListItemUi(serverListStrings) }
                        .filter { it.id != null }
                        .toImmutableList()
                    updateState { current ->
                        if (current.serverSearchQuery.trim() != query) current else {
                            current.copy(
                                serverSearchLoading = false,
                                serverSearchResults = servers,
                                serverSearchNotFound = servers.isEmpty(),
                                serverSearchError = false,
                            )
                        }
                    }
                }
                is Result.Error -> updateState { current ->
                    if (current.serverSearchQuery.trim() != query) current else {
                        current.copy(
                            serverSearchLoading = false,
                            serverSearchNotFound = false,
                            serverSearchError = true,
                        )
                    }
                }
            }
        } catch (error: Throwable) {
            error.rethrowIfCancellation()
            updateState { current ->
                if (current.serverSearchQuery.trim() != query) current else {
                    current.copy(
                        serverSearchLoading = false,
                        serverSearchNotFound = false,
                        serverSearchError = true,
                    )
                }
            }
        }
    }

    private fun selectServer(id: Long) {
        val server = _state.value.serverSearchResults.firstOrNull { it.id == id } ?: return
        serverSearchJob?.cancel()
        updateState { it.copy(selectedServer = server) }
        loadServerRoster(id)
    }

    /**
     * Fetches the roster for an already-selected server. Split out of [selectServer]
     * so retry has something to call: [selectServer] resolves its server from
     * `serverSearchResults`, which is cleared once a selection is made.
     */
    private fun loadServerRoster(id: Long) {
        serverPlayersJob?.cancel()
        updateState {
            it.copy(
                serverPlayersLoading = true,
                serverPlayers = persistentListOf(),
                selectedServerPlayerIds = persistentSetOf(),
                serverRosterAvailability = null,
                serverRosterReason = null,
                serverRosterTruncated = false,
            )
        }
        serverPlayersJob = coroutineScope.launch {
            try {
                when (val result = getServerPlayersUseCase(id).first()) {
                    is Result.Success -> {
                        if (result.data.serverId != id) {
                            markRosterFailed(id, ServerPlayerRosterReason.TEMPORARILY_UNAVAILABLE)
                        } else {
                            updateState { current ->
                                if (current.selectedServer?.id != id) current else {
                                    current.copy(
                                        serverPlayersLoading = false,
                                        serverPlayers = result.data.players
                                            .distinctBy { it.sourcePlayerId }
                                            .toImmutableList(),
                                        selectedServerPlayerIds = persistentSetOf(),
                                        serverRosterAvailability = result.data.availability,
                                        serverRosterReason = result.data.reason,
                                        serverRosterTruncated = result.data.truncated,
                                    )
                                }
                            }
                        }
                    }
                    is Result.Error ->
                        markRosterFailed(id, ServerPlayerRosterReason.TEMPORARILY_UNAVAILABLE)
                }
            } catch (error: Throwable) {
                error.rethrowIfCancellation()
                markRosterFailed(id, ServerPlayerRosterReason.TEMPORARILY_UNAVAILABLE)
            }
        }
    }

    /**
     * [reason] is always TEMPORARILY_UNAVAILABLE from local call sites: a transport
     * failure or a mismatched response says nothing about whether the server itself
     * can be queried, and rendering it as permanent would withdraw the retry.
     * NOT_QUERYABLE reaches the UI only when the server actually says so.
     */
    private fun markRosterFailed(serverId: Long, reason: ServerPlayerRosterReason) {
        updateState { current ->
            if (current.selectedServer?.id != serverId) current else {
                current.copy(
                    serverPlayersLoading = false,
                    serverPlayers = persistentListOf(),
                    selectedServerPlayerIds = persistentSetOf(),
                    serverRosterAvailability = ServerPlayerRosterAvailability.UNAVAILABLE,
                    serverRosterReason = reason,
                    serverRosterTruncated = false,
                )
            }
        }
    }

    private fun changeServer() {
        serverPlayersJob?.cancel()
        addServerPlayersJob?.cancel()
        updateState {
            it.copy(
                selectedServer = null,
                serverPlayersLoading = false,
                serverPlayers = persistentListOf(),
                selectedServerPlayerIds = persistentSetOf(),
                serverRosterAvailability = null,
                serverRosterReason = null,
                serverRosterTruncated = false,
                isAddingServerPlayers = false,
            )
        }
    }

    private fun onServerPlayerFilterChange(value: String) {
        updateState { it.copy(serverPlayerFilter = value) }
    }

    private fun toggleServerPlayer(sourcePlayerId: String) {
        val current = _state.value
        val candidate = current.serverPlayers.firstOrNull {
            it.sourcePlayerId == sourcePlayerId
        } ?: return
        // A missing Steam ID is not a dead end: the display name resolves through the same
        // Steam lookup the manual tab uses.
        if (candidate.steamId != null && candidate.steamId in current.steamIds) return

        if (sourcePlayerId in current.selectedServerPlayerIds) {
            updateState {
                it.copy(
                    selectedServerPlayerIds =
                        (it.selectedServerPlayerIds - sourcePlayerId).toImmutableSet(),
                )
            }
            return
        }
        // Bounded by whichever comes first: the per-add cap, or the room left under the
        // backend's per-raid ceiling. Bulk picking makes the latter easy to hit.
        val remainingRoom = MAX_PLAYERS_PER_RAID - current.steamIds.size
        val cap = minOf(MAX_PLAYERS_PER_ADD, remainingRoom.coerceAtLeast(0))
        if (current.selectedServerPlayerIds.size >= cap) {
            coroutineScope.launch {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.raid_player_selection_limit,
                            cap,
                        ),
                        duration = Duration.SHORT,
                    )
                )
            }
            return
        }
        updateState {
            it.copy(
                selectedServerPlayerIds =
                    (it.selectedServerPlayerIds + sourcePlayerId).toImmutableSet(),
            )
        }
    }

    private fun addServerPlayers() {
        val current = _state.value
        if (current.isAddingServerPlayers || current.selectedServerPlayerIds.isEmpty()) return
        val selectedPlayers = current.serverPlayers
            .filter { it.sourcePlayerId in current.selectedServerPlayerIds }
            .take(MAX_PLAYERS_PER_ADD)
        if (selectedPlayers.isEmpty()) return

        // The native roster (A2S) carries display names only — the backend resolves them
        // to Steam profiles through its persona-name lookup; an explicit Steam ID (legacy
        // fallback path) is used directly when present.
        val queries = selectedPlayers
            .mapNotNull { player ->
                player.steamId?.takeIf { it.isNotBlank() }
                    ?: player.displayName.takeIf { it.isNotBlank() }
            }
            .distinct()
        if (queries.isEmpty()) return
        val existingSteamIds = current.steamIds.toSet()
        addServerPlayersJob?.cancel()
        updateState { it.copy(isAddingServerPlayers = true) }
        addServerPlayersJob = coroutineScope.launch {
            try {
                when (val result = searchSteamUserUseCase(queries).first()) {
                    is Result.Success -> {
                        val matchedUsers = result.data
                            .distinctBy { it.steamId }
                            .take(queries.size)
                        val newlyAddedUsers = matchedUsers.filterNot {
                            it.steamId in existingSteamIds
                        }
                        if (matchedUsers.isEmpty()) {
                            updateState { it.copy(isAddingServerPlayers = false) }
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = stringProvider.get(
                                        SharedRes.strings.raid_players_not_resolved
                                    ),
                                    duration = Duration.SHORT,
                                )
                            )
                            return@launch
                        }
                        val partial = matchedUsers.size < queries.size
                        updateState { state ->
                            val merged = state.copy(
                                steamIds = (state.steamIds + matchedUsers.map { it.steamId })
                                    .distinct()
                                    .toImmutableList(),
                                knownUsers = (state.knownUsers + matchedUsers.associateBy { it.steamId })
                                    .toImmutableMap(),
                            )
                            // A partial add tells the user to retry the rest, so keep the picker
                            // open for them; only a clean run closes it.
                            if (partial) {
                                merged.copy(
                                    isAddingServerPlayers = false,
                                    selectedServerPlayerIds = persistentSetOf(),
                                )
                            } else {
                                merged.resetPlayerPicker()
                            }
                        }
                        val message = if (partial) {
                            stringProvider.get(
                                SharedRes.strings.raid_players_added_partial,
                                newlyAddedUsers.size,
                                queries.size,
                            )
                        } else {
                            stringProvider.get(
                                SharedRes.strings.raid_players_added_count,
                                newlyAddedUsers.size,
                            )
                        }
                        snackbarController.sendEvent(
                            SnackbarEvent(message = message, duration = Duration.SHORT)
                        )
                    }
                    is Result.Error -> {
                        updateState { it.copy(isAddingServerPlayers = false) }
                        snackbarController.sendEvent(
                            SnackbarEvent(
                                message = result.exception.toUserMessage(stringProvider)
                                    ?: stringProvider.get(SharedRes.strings.error_unknown),
                                duration = Duration.SHORT,
                            )
                        )
                    }
                }
            } catch (error: Throwable) {
                error.rethrowIfCancellation()
                updateState { it.copy(isAddingServerPlayers = false) }
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = error.toUserMessage(stringProvider)
                            ?: stringProvider.get(SharedRes.strings.error_unknown),
                        duration = Duration.SHORT,
                    )
                )
            }
        }
    }

    private fun searchUser() {
        val rawQuery = _state.value.searchQuery

        val query = rawQuery.trim()
        if (query.isEmpty()) {
            updateState {
                it.copy(
                    searchNotFound = false,
                    searchAmbiguous = false,
                    searchUnavailable = false,
                    searchError = false,
                )
            }
            return
        }
        manualSearchJob?.cancel()
        manualSearchJob = coroutineScope.launch {
            updateState {
                it.copy(
                    searchLoading = true,
                    foundUsers = persistentListOf(),
                    searchNotFound = false,
                    searchAmbiguous = false,
                    searchUnavailable = false,
                    searchError = false,
                )
            }
            try {
                when (val result = searchSteamUserUseCase.withResults(listOf(query)).first()) {
                    is Result.Success -> {
                        val queryResult = result.data.results.firstOrNull { candidateResult ->
                            candidateResult.query.equals(query, ignoreCase = true)
                        } ?: result.data.results.singleOrNull()
                        val candidates = queryResult?.candidates ?: result.data.players
                        val status = queryResult?.status ?: if (candidates.isEmpty()) {
                            SteamPlayerSearchStatus.NOT_FOUND
                        } else if (candidates.size > 1) {
                            SteamPlayerSearchStatus.AMBIGUOUS
                        } else {
                            SteamPlayerSearchStatus.FOUND
                        }
                        updateState {
                            it.copy(
                                foundUsers = candidates.toImmutableList(),
                                searchLoading = false,
                                searchNotFound = status == SteamPlayerSearchStatus.NOT_FOUND,
                                searchAmbiguous = status == SteamPlayerSearchStatus.AMBIGUOUS,
                                searchUnavailable = status == SteamPlayerSearchStatus.UNAVAILABLE,
                                searchError = false,
                            )
                        }
                    }
                    is Result.Error -> updateState {
                        it.copy(
                            searchLoading = false,
                            searchNotFound = false,
                            searchAmbiguous = false,
                            searchUnavailable = false,
                            searchError = true,
                        )
                    }
                }
            } catch (error: Throwable) {
                error.rethrowIfCancellation()
                updateState {
                    it.copy(
                        searchLoading = false,
                        searchNotFound = false,
                        searchAmbiguous = false,
                        searchUnavailable = false,
                        searchError = true,
                    )
                }
            }
        }
    }

    private fun addFoundUsers() {
        val current = _state.value
        if (current.selectedFoundIds.isEmpty()) return
        val toAdd = current.selectedFoundIds.mapNotNull(current.selectedFoundUsers::get)
        val newIds = (current.steamIds + toAdd.map { it.steamId }).distinct()
        val mergedUsers = current.knownUsers + toAdd.associateBy { it.steamId }
        manualSearchJob?.cancel()
        updateState {
            it.copy(
                steamIds = newIds.toImmutableList(),
                knownUsers = mergedUsers.toImmutableMap(),
            ).resetPlayerPicker()
        }
    }

    private fun dismissPlayerPicker() {
        manualSearchJob?.cancel()
        serverSearchJob?.cancel()
        serverPlayersJob?.cancel()
        addServerPlayersJob?.cancel()
        updateState { it.resetPlayerPicker() }
    }

    private fun RaidFormState.resetPlayerPicker(): RaidFormState = copy(
        searchDialogVisible = false,
        searchQuery = "",
        searchLoading = false,
        foundUsers = persistentListOf(),
        selectedFoundIds = persistentSetOf(),
        selectedFoundUsers = persistentMapOf(),
        searchNotFound = false,
        searchAmbiguous = false,
        searchUnavailable = false,
        searchError = false,
        playerPickerMode = RaidPlayerPickerMode.SERVER,
        serverSearchQuery = "",
        serverSearchLoading = false,
        serverSearchResults = persistentListOf(),
        serverSearchNotFound = false,
        serverSearchError = false,
        selectedServer = null,
        serverPlayersLoading = false,
        serverPlayers = persistentListOf(),
        serverPlayerFilter = "",
        selectedServerPlayerIds = persistentSetOf(),
        serverRosterAvailability = null,
        serverRosterReason = null,
        serverRosterTruncated = false,
        isAddingServerPlayers = false,
    )

    private fun saveRaid() {
        val current = _state.value
        if (current.name.isBlank()) {
            updateState { it.copy(nameError = true) }
            return
        }
        val isCreating = current.id == null
        if (isCreating && !current.isPro && existingRaidCount >= raidLimit) {
            showRaidLimitSnackbar()
            return
        }
        val id = current.id ?: Clock.System.now().toEpochMilliseconds().toString()
        val parsed = currentDateTimeOrNull()
        if (parsed == null) {
            updateState { it.copy(dateTimeError = RaidDateTimeError.UNPARSEABLE) }
            return
        }
        val untouched = parsed == initialDateTime
        // A default chosen when the form opened can go stale while the user fills in the rest.
        // Rolling it forward beats failing on a field they never touched.
        val dateTime = if (isCreating && untouched && parsed.isInPast()) {
            defaultRaidDateTime().also { rolled -> updateState { it.withDateTime(rolled) } }
        } else {
            parsed
        }
        // An existing raid that has already started still has to be editable — otherwise a rename
        // or a notification change is blocked forever. Only a changed time must be in the future.
        val mustBeFuture = isCreating || !untouched
        if (mustBeFuture && dateTime.isInPast()) {
            updateState { it.copy(dateTimeError = RaidDateTimeError.IN_PAST) }
            coroutineScope.launch {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.raid_date_in_past),
                        duration = Duration.SHORT
                    )
                )
            }
            return
        }
        if (
            current.raidStartReminderEnabled &&
            current.isPro &&
            !alarmScheduler.canScheduleExactAlarms()
        ) {
            coroutineScope.launch {
                requestExactAlarmPermissionIfNeeded(
                    SharedRes.strings.exact_alarm_permission_required
                )
            }
            return
        }
        val raid = Raid(
            id = id,
            name = current.name,
            dateTime = dateTime,
            steamIds = current.steamIds,
            description = current.description.ifBlank { null },
            raidStartReminderEnabled = current.raidStartReminderEnabled && current.isPro,
            presenceOfflineToOnlineEnabled =
                current.presenceOfflineToOnlineEnabled && current.isPro,
            presenceOnlineToOfflineEnabled =
                current.presenceOnlineToOfflineEnabled && current.isPro,
        )
        saveJob?.cancel()
        val isNewRaid = current.id == null
        saveJob = coroutineScope.launch {
            val flow = if (current.id == null) {
                createRaidUseCase(raid)
            } else {
                updateRaidUseCase(raid)
            }
            updateState { it.copy(isSaving = true) }
            flow
                .catch { e ->
                    e.rethrowIfCancellation()
                    if (e is RaidLimitException) {
                        showRaidLimitSnackbar()
                    } else {
                        snackbarController.sendEvent(
                            SnackbarEvent(
                                message = e.toUserMessage(stringProvider)
                                    ?: stringProvider.get(SharedRes.strings.error_unknown),
                                duration = Duration.SHORT
                            )
                        )
                    }
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            alarmScheduler.cancel(raid)
                            if (raid.raidStartReminderEnabled) {
                                alarmScheduler.schedule(raid)
                            }
                            if (isNewRaid) {
                                analytics.log(
                                    AnalyticsEvent.RaidCreated(
                                        playerCount = raid.steamIds.size,
                                        hasStartReminder = raid.raidStartReminderEnabled,
                                    )
                                )
                                reviewPromptCoordinator.onPositiveInteraction(ReviewTrigger.RAID_CREATED)
                            }
                            val showNotificationSettings =
                                raid.hasPresenceAlertsEnabled() &&
                                    shouldShowPresenceAlertNotificationSettings()
                            _uiEvent.send(UiEvent.NavigateUp)
                            if (showNotificationSettings) {
                                showPresenceAlertNotificationSettingsSnackbar()
                            }
                        }
                        is Result.Error -> {
                            if (result.exception is RaidLimitException) {
                                showRaidLimitSnackbar()
                            } else {
                                snackbarController.sendEvent(
                                    SnackbarEvent(
                                        message = result.exception.toUserMessage(stringProvider)
                                            ?: stringProvider.get(SharedRes.strings.error_unknown),
                                        duration = Duration.SHORT
                                    )
                                )
                            }
                        }
                    }
                }
            updateState { it.copy(isSaving = false) }
        }
    }

    private fun Raid.hasPresenceAlertsEnabled(): Boolean =
        steamIds.isNotEmpty() && (presenceOfflineToOnlineEnabled || presenceOnlineToOfflineEnabled)

    private companion object {
        const val MIN_SERVER_SEARCH_LENGTH = 2
        const val SERVER_SEARCH_DEBOUNCE_MS = 300L
        const val MAX_PLAYERS_PER_ADD = 50

        /** Mirrors the backend's per-request Steam-ID ceiling. */
        const val MAX_PLAYERS_PER_RAID = 100

        /** Guards the DST search in [defaultRaidDateTime] against looping. */
        const val MAX_DEFAULT_HOUR_SHIFT = 3
    }
}
