package pl.cuyer.rusthub.presentation.features.raid

import dev.icerock.moko.permissions.DeniedAlwaysException
import dev.icerock.moko.permissions.DeniedException
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.RequestCanceledException
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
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
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.RaidLimitException
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.usecase.CreateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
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
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.rethrowIfCancellation
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class RaidFormViewModel(
    raid: Raid?,
    private val createRaidUseCase: CreateRaidUseCase,
    private val updateRaidUseCase: UpdateRaidUseCase,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val alarmScheduler: AlarmScheduler,
    private val permissionsController: PermissionsController,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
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

    private val initialDateTime = raid?.dateTime ?: Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

    private val _state = MutableStateFlow(
        RaidFormState(
            id = raid?.id,
            name = raid?.name.orEmpty(),
            dateTime = "${initialDateTime.date} ${initialDateTime.time.toString().substring(0, 5)}",
            steamIds = raid?.steamIds?.toImmutableList() ?: persistentListOf(),
            description = raid?.description.orEmpty(),
            isPrefetchingUsers = raid?.steamIds?.isNotEmpty() == true,
            raidStartReminderEnabled = raid?.raidStartReminderEnabled == true,
            presenceOfflineToOnlineEnabled = raid?.presenceOfflineToOnlineEnabled == true,
            presenceOnlineToOfflineEnabled = raid?.presenceOnlineToOfflineEnabled == true,
        )
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var saveJob: Job? = null
    private var prefetchJob: Job? = null
    private var subscriptionJob: Job? = null
    private var refreshUserJob: Job? = null
    private var userJob: Job? = null
    private var existingRaidCount: Int = 0
    private var currentUser: User? = null

    init {
        getUserPreferencesUseCase()
            .map { it.limits.raids }
            .distinctUntilChanged()
            .onEach { limit ->
                raidLimit = limit
                _state.update { it.copy(raidLimit = limit) }
            }
            .launchIn(coroutineScope)
        if (_state.value.steamIds.isNotEmpty()) {
            prefetchKnownUsers(_state.value.steamIds)
        }
        observeUser()
        refreshSubscription()
        observeRaidsCount()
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
                .catch { e ->
                    e.rethrowIfCancellation()
                    _state.update { it.copy(isPro = true, subscriptionKnown = false) }
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            val isPro = result.data.grantsAdFreeAccess()
                            _state.update { state ->
                                state.copy(
                                    isPro = isPro,
                                    subscriptionKnown = true,
                                    raidStartReminderEnabled =
                                        state.raidStartReminderEnabled && isPro,
                                    presenceOfflineToOnlineEnabled =
                                        state.presenceOfflineToOnlineEnabled && isPro,
                                    presenceOnlineToOfflineEnabled =
                                        state.presenceOnlineToOfflineEnabled && isPro,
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
                .catch { e -> e.rethrowIfCancellation() }
                .collectLatest { }
        }
    }

    private fun observeUser() {
        userJob?.cancel()
        userJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { user ->
                currentUser = user
                refreshSubscription()
            }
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
            is RaidFormAction.OnNameChange -> _state.update { it.copy(name = action.value, nameError = false) }
            is RaidFormAction.OnDateTimeChange -> _state.update { it.copy(dateTime = action.value) }
            is RaidFormAction.OnAddPlayersClick -> _state.update { it.copy(searchDialogVisible = true) }
            is RaidFormAction.OnSearchQueryChange -> _state.update { it.copy(searchQuery = action.value) }
            RaidFormAction.OnSearchUser -> searchUser()
            is RaidFormAction.OnToggleFoundUser -> _state.update { state ->
                val selectedFoundIds = if (action.id in state.selectedFoundIds) {
                    state.selectedFoundIds - action.id
                } else {
                    state.selectedFoundIds + action.id
                }
                state.copy(selectedFoundIds = selectedFoundIds.toImmutableSet())
            }
            RaidFormAction.OnAddFoundUsers -> addFoundUsers()
            RaidFormAction.OnDismissSearch -> _state.update {
                it.copy(
                    searchDialogVisible = false,
                    searchQuery = "",
                    foundUsers = persistentListOf(),
                    selectedFoundIds = persistentSetOf(),
                    searchNotFound = false
                )
            }
            is RaidFormAction.OnRemoveSteamId -> _state.update { state ->
                state.copy(steamIds = state.steamIds.filterNot { it == action.id }.toImmutableList())
            }
            is RaidFormAction.OnDescriptionChange -> _state.update { it.copy(description = action.value) }
            is RaidFormAction.OnToggleRaidStartReminder -> onToggleRaidStartReminder(action.enabled)
            is RaidFormAction.OnTogglePresenceOfflineToOnline ->
                onTogglePresenceOfflineToOnline(action.enabled)
            is RaidFormAction.OnTogglePresenceOnlineToOffline ->
                onTogglePresenceOnlineToOffline(action.enabled)
            RaidFormAction.OnResume -> {
                refreshSubscription()
                refreshUser()
            }
            RaidFormAction.OnUpgradeClick -> navigateToUpgrade()
            RaidFormAction.OnSave -> saveRaid()
        }
    }

    private fun onToggleRaidStartReminder(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            _state.update { it.copy(raidStartReminderEnabled = false) }
            return
        }
        requestNotificationPermission {
            if (!requestExactAlarmPermissionIfNeeded(
                    SharedRes.strings.exact_alarm_permission_required
                )
            ) return@requestNotificationPermission
            _state.update { it.copy(raidStartReminderEnabled = true) }
        }
    }

    private fun onTogglePresenceOfflineToOnline(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            _state.update { it.copy(presenceOfflineToOnlineEnabled = false) }
            return
        }
        requestNotificationPermission {
            _state.update { it.copy(presenceOfflineToOnlineEnabled = true) }
        }
    }

    private fun onTogglePresenceOnlineToOffline(enabled: Boolean) {
        val current = _state.value
        if (enabled && !current.isPro) {
            showRaidNotificationsProOnlySnackbar()
            return
        }
        if (!enabled) {
            _state.update { it.copy(presenceOnlineToOfflineEnabled = false) }
            return
        }
        requestNotificationPermission {
            _state.update { it.copy(presenceOnlineToOfflineEnabled = true) }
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
            try {
                permissionsController.providePermission(Permission.REMOTE_NOTIFICATION)
                onGranted()
            } catch (_: DeniedAlwaysException) {
                permissionsController.openAppSettings()
            } catch (_: DeniedException) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.raid_notification_permission_required
                        ),
                        duration = Duration.SHORT,
                    )
                )
            } catch (_: RequestCanceledException) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.raid_notification_permission_required
                        ),
                        duration = Duration.SHORT,
                    )
                )
            }
        }
    }

    private suspend fun shouldShowPresenceAlertNotificationSettings(): Boolean {
        return try {
            permissionsController.providePermission(Permission.REMOTE_NOTIFICATION)
            false
        } catch (_: DeniedAlwaysException) {
            true
        } catch (_: DeniedException) {
            true
        } catch (_: RequestCanceledException) {
            true
        }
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
            _state.update { it.copy(isPrefetchingUsers = true) }
            try {
                when (val result = searchSteamUserUseCase(ids).first()) {
                    is Result.Success -> _state.update { state ->
                        state.copy(
                            knownUsers = (state.knownUsers + result.data.associateBy { it.steamId }).toImmutableMap(),
                        )
                    }
                    is Result.Error -> Unit
                }
            } finally {
                _state.update { it.copy(isPrefetchingUsers = false) }
            }
        }
    }

    private fun searchUser() {
        val rawQuery = _state.value.searchQuery

        val queries = rawQuery.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        if (queries.isEmpty()) {
            _state.update {
                it.copy(searchNotFound = true, selectedFoundIds = persistentSetOf())
            }
            return
        }
        coroutineScope.launch {
            _state.update {
                it.copy(
                    searchLoading = true,
                    foundUsers = persistentListOf(),
                    searchNotFound = false,
                    selectedFoundIds = persistentSetOf()
                )
            }
            when (val result = searchSteamUserUseCase(queries).first()) {
                is Result.Success -> _state.update {
                    it.copy(
                        foundUsers = result.data.toImmutableList(),
                        searchLoading = false,
                        searchNotFound = result.data.isEmpty()
                    )
                }
                is Result.Error -> _state.update {
                    it.copy(searchLoading = false, searchNotFound = true)
                }
            }
        }
    }

    private fun addFoundUsers() {
        val current = _state.value
        val toAdd = if (current.selectedFoundIds.isNotEmpty()) {
            current.foundUsers.filter { it.steamId in current.selectedFoundIds }
        } else {
            current.foundUsers
        }
        val newIds = (current.steamIds + toAdd.map { it.steamId }).distinct()
        val mergedUsers = current.knownUsers + toAdd.associateBy { it.steamId }
        _state.update {
            it.copy(
                steamIds = newIds.toImmutableList(),
                knownUsers = mergedUsers.toImmutableMap(),
                searchDialogVisible = false,
                searchQuery = "",
                foundUsers = persistentListOf(),
                selectedFoundIds = persistentSetOf(),
                searchNotFound = false
            )
        }
    }

    private fun saveRaid() {
        val current = _state.value
        if (current.name.isBlank()) {
            _state.update { it.copy(nameError = true) }
            return
        }
        val isCreating = current.id == null
        if (isCreating && !current.isPro && existingRaidCount >= raidLimit) {
            showRaidLimitSnackbar()
            return
        }
        val id = current.id ?: Clock.System.now().toEpochMilliseconds().toString()
        val dateTime = try {
            LocalDateTime.parse(current.dateTime.replace(' ', 'T'))
        } catch (_: Exception) {
            LocalDateTime.parse("1970-01-01T00:00")
        }
        if (dateTime.toInstant(TimeZone.currentSystemDefault()) <= Clock.System.now()) {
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
            _state.update { it.copy(isSaving = true) }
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
            _state.update { it.copy(isSaving = false) }
        }
    }

    private fun Raid.hasPresenceAlertsEnabled(): Boolean =
        steamIds.isNotEmpty() && (presenceOfflineToOnlineEnabled || presenceOnlineToOfflineEnabled)
}
