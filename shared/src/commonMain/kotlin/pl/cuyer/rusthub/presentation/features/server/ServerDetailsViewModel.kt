package pl.cuyer.rusthub.presentation.features.server

import dev.icerock.moko.permissions.PermissionsController
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.model.toUiModel
import pl.cuyer.rusthub.domain.usecase.GetServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleActionResult
import pl.cuyer.rusthub.domain.usecase.ToggleFavouriteUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleSubscriptionUseCase
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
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
import pl.cuyer.rusthub.util.NotificationPermissionResult
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.resolveNotificationPermission
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.math.roundToInt

class ServerDetailsViewModel(
    private val clipboardHandler: ClipboardHandler,
    private val snackbarController: SnackbarController,
    private val shareHandler: ShareHandler,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val getServerDetailsUseCase: GetServerDetailsUseCase,
    private val toggleFavouriteUseCase: ToggleFavouriteUseCase,
    private val toggleSubscriptionUseCase: ToggleSubscriptionUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val permissionsController: PermissionsController,
    private val stringProvider: StringProvider,
    private val serverName: String?,
    private val serverId: Long?,
    private val connectivityObserver: ConnectivityObserver,
    private val analytics: AppAnalytics,
) : BaseViewModel() {
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(ServerDetailsState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var toggleJob: Job? = null
    private var browseReported = false
    private var subscriptionJob: Job? = null
    private var serverDetailsJob: Job? = null
    private var userJob: Job? = null
    private var connectivityJob: Job? = null
    private var emailConfirmed: Boolean = true

    // Przechowuje aktualnego użytkownika
    private var currentUser: User? = null

    init {
        assignInitialData()
        assignInitialServerDetailsJob()
        observeUser()
        observeConnectivity()
    }

    fun onAction(action: ServerDetailsAction) {
        when (action) {
            is ServerDetailsAction.OnSaveToClipboard -> saveIpToClipboard(action.ipAddress)
            ServerDetailsAction.OnToggleFavourite -> toggleFavourite()
            ServerDetailsAction.OnToggleFollow -> handleFollowAction()
            ServerDetailsAction.OnDismissSubscriptionDialog -> Unit
            ServerDetailsAction.OnDismissNotificationInfo -> showNotificationInfo(false)
            ServerDetailsAction.OnSubscribe -> handleSubscribeAction()
            ServerDetailsAction.OnShare -> shareServer()
            ServerDetailsAction.OnShowMap -> showMapDialog(true)
            ServerDetailsAction.OnDismissMap -> showMapDialog(false)
            ServerDetailsAction.OnRefresh -> refreshDetails()
        }
    }

    private fun assignInitialData() {
        _state.update {
            it.copy(
                serverId = serverId,
                serverName = serverName,
                details = it.details
            )
        }
    }

    private fun refreshDetails() {
        val id = state.value.serverId ?: serverId ?: return
        changeIsLoading(true)
        serverDetailsJob = observeServerDetails(id)
    }

    private fun assignInitialServerDetailsJob() {
        serverId?.let {
            serverDetailsJob = observeServerDetails(it)
        }
    }

    private fun observeUser() {
        userJob?.cancel()

        userJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { user ->
                emailConfirmed = user?.emailConfirmed == true
                currentUser = user
            }
            .launchIn(coroutineScope)
    }

    private fun saveIpToClipboard(ipAddress: String) {
        clipboardHandler.copyToClipboard(
            stringProvider.get(SharedRes.strings.server_address),
            "client.connect $ipAddress"
        )
        coroutineScope.launch {
            snackbarController.sendEvent(
                event = SnackbarEvent(
                    message = stringProvider.get(
                        SharedRes.strings.saved_to_clipboard,
                        ipAddress
                    ),
                    duration = Duration.SHORT
                )
            )
        }
    }

    private fun shareServer() {
        val ip = state.value.details?.serverIp ?: return
        shareHandler.share("client.connect $ip")
    }


    private fun toggleFavourite() {
        val id = state.value.serverId ?: return
        val details = state.value.details ?: return
        val add = details.isFavorite != true

        if (requiresEmailConfirmation()) {
            showUnconfirmedSnackbar()
            return
        }

        toggleJob?.cancel()

        toggleJob = coroutineScope.launch {
            runFavouriteToggle(id = id, add = add, announce = true)
        }
    }

    /**
     * Runs the favourite toggle to completion and reports whether it landed.
     *
     * The follow control needs both halves of that: it may only arm the alert
     * once the bookmark is actually stored, and it replaces the per-half
     * snackbars with a single message - hence [announce].
     */
    private suspend fun runFavouriteToggle(
        id: Long,
        add: Boolean,
        announce: Boolean,
    ): Boolean {
        var succeeded = false
        toggleFavouriteUseCase(id, add)
            .catchAndLog {
                showErrorSnackbar(
                    stringProvider.get(
                        if (add) SharedRes.strings.error_add_favourite
                            else SharedRes.strings.error_remove_favourite
                    )
                )
            }
            .collectLatest { result ->
                when (result) {
                    is ToggleActionResult.Success, is ToggleActionResult.Queued -> {
                        succeeded = true
                        serverDetailsJob = observeServerDetails(id)
                        if (announce) {
                            snackbarController.sendEvent(
                                event = SnackbarEvent(
                                    message = if (add) {
                                        stringProvider.get(
                                            SharedRes.strings.added_to_favourites,
                                            state.value.serverName ?: ""
                                        )
                                    } else {
                                        stringProvider.get(
                                            SharedRes.strings.removed_from_favourites,
                                            state.value.serverName ?: ""
                                        )
                                    },
                                    duration = Duration.SHORT
                                )
                            )
                        }
                        if (result is ToggleActionResult.Success && add) {
                            analytics.log(AnalyticsEvent.FavouriteAdded(id))
                            reviewPromptCoordinator.onPositiveInteraction(
                                ReviewTrigger.SERVER_FAVOURITED
                            )
                        }
                        if (result is ToggleActionResult.Queued) {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = stringProvider.get(SharedRes.strings.will_sync_when_online),
                                    duration = Duration.SHORT
                                )
                            )
                        }
                    }
                    is ToggleActionResult.Error -> when (result.exception) {
                        is FavoriteLimitException -> showLimitSnackbar(
                            message = favouriteLimitMessage(),
                            limit = AnalyticsEvent.Limit.FAVOURITE
                        )
                        else -> showErrorSnackbar(
                            stringProvider.get(
                                if (add) SharedRes.strings.error_add_favourite
                                else SharedRes.strings.error_remove_favourite
                            )
                        )
                    }
                }
            }
        return succeeded
    }

    private fun toggleSubscription() {
        val id = state.value.serverId ?: return
        val details = state.value.details ?: return
        val subscribed = details.isSubscribed != true

        subscriptionJob?.cancel()

        subscriptionJob = coroutineScope.launch {
            runSubscriptionToggle(id = id, subscribed = subscribed, announce = true)
        }
    }

    /** @see runFavouriteToggle - same split, for the alert half of following. */
    private suspend fun runSubscriptionToggle(
        id: Long,
        subscribed: Boolean,
        announce: Boolean,
    ): Boolean {
        var succeeded = false
        toggleSubscriptionUseCase(id, subscribed)
            .catchAndLog {
                showErrorSnackbar(
                    stringProvider.get(
                        if (subscribed) SharedRes.strings.error_subscribe_notifications
                        else SharedRes.strings.error_unsubscribe_notifications
                    )
                )
            }
            .collectLatest { result ->
                when (result) {
                    is ToggleActionResult.Success, is ToggleActionResult.Queued -> {
                        succeeded = true
                        serverDetailsJob = observeServerDetails(id)
                        if (announce) {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = if (subscribed) {
                                        stringProvider.get(SharedRes.strings.subscribed_to_notifications)
                                    } else {
                                        stringProvider.get(SharedRes.strings.unsubscribed_from_notifications)
                                    },
                                    duration = Duration.SHORT
                                )
                            )
                        }
                        if (result is ToggleActionResult.Success && subscribed) {
                            analytics.log(AnalyticsEvent.NotificationSubscribed(id))
                            reviewPromptCoordinator.onPositiveInteraction(
                                ReviewTrigger.SERVER_NOTIFICATIONS_ENABLED
                            )
                        }
                        if (result is ToggleActionResult.Queued) {
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = stringProvider.get(SharedRes.strings.will_sync_when_online),
                                    duration = Duration.SHORT
                                )
                            )
                        }
                    }
                    is ToggleActionResult.Error -> when (result.exception) {
                        is SubscriptionLimitException -> showLimitSnackbar(
                            message = notificationLimitMessage(),
                            limit = AnalyticsEvent.Limit.NOTIFICATION
                        )
                        else -> showErrorSnackbar(
                            stringProvider.get(
                                if (subscribed) SharedRes.strings.error_subscribe_notifications
                                else SharedRes.strings.error_unsubscribe_notifications
                            )
                        )
                    }
                }
            }
        return succeeded
    }

    private fun navigateSubscription() {
        coroutineScope.launch {
            val isAnonymous = currentUser?.provider?.isAnonymous == true
            val id = state.value.serverId ?: serverId ?: -1L
            val name = state.value.serverName ?: serverName ?: ""
            if (isAnonymous) {
                _uiEvent.send(UiEvent.Navigate(UpgradeAccount(ServerDetails(id, name))))
            } else {
                _uiEvent.send(UiEvent.Navigate(Subscription(source = ServerDetails(id, name))))
            }
        }
    }

    private fun navigateConfirmEmail() {
        coroutineScope.launch {
            val id = state.value.serverId ?: serverId ?: -1L
            val name = state.value.serverName ?: serverName ?: ""
            _uiEvent.send(UiEvent.Navigate(ConfirmEmail(source = ServerDetails(id, name))))
        }
    }

    private fun showNotificationInfo(show: Boolean) {
        _state.update {
            it.copy(
                showNotificationInfo = show
            )
        }
    }

    private fun showMapDialog(show: Boolean) {
        _state.update {
            it.copy(
                showMap = show
            )
        }
    }

    private fun handleSubscribeAction() {
        coroutineScope.launch {
            if (requiresEmailConfirmation()) {
                showUnconfirmedSnackbar()
                return@launch
            }
            val details = state.value.details
            // Only nextWipe: the server stopped emitting next_map_wipe, so
            // nextMapWipe is permanently null and testing it never changed the
            // outcome.
            if (details?.nextWipe == null) {
                snackbarController.sendEvent(
                    SnackbarEvent(stringProvider.get(SharedRes.strings.no_wipe_for_subscription))
                )
                return@launch
            }
            when (permissionsController.resolveNotificationPermission()) {
                NotificationPermissionResult.GRANTED -> toggleSubscription()
                NotificationPermissionResult.DENIED_ALWAYS ->
                    permissionsController.openAppSettings()

                NotificationPermissionResult.DENIED -> showNotificationInfo(true)
            }
        }
    }

    /**
     * The merged bookmark-and-alert control.
     *
     * Turning following on must never fail: the favourite is the source of
     * truth for the concept and always lands, and the wipe alert is layered on
     * top as best effort. A server with no known wipe schedule - most of the
     * catalogue - is followed just the same rather than refused, and picks up
     * its alert once a schedule is detected.
     */
    private fun handleFollowAction() {
        val id = state.value.serverId ?: return
        val details = state.value.details ?: return

        if (requiresEmailConfirmation()) {
            showUnconfirmedSnackbar()
            return
        }

        val following = details.isFavorite == true

        toggleJob?.cancel()
        toggleJob = coroutineScope.launch {
            // The follow control owns every message on this path, so both
            // halves stay silent and the vocabulary stays "follow", never
            // "favourite".
            val landed = runFavouriteToggle(
                id = id,
                add = !following,
                announce = false,
            )
            if (!landed) return@launch

            if (following) {
                // Unfollowing drops the alert along with the bookmark.
                if (details.isSubscribed == true) {
                    runSubscriptionToggle(id = id, subscribed = false, announce = false)
                }
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.unfollowed_server,
                            state.value.serverName ?: ""
                        ),
                        duration = Duration.SHORT
                    )
                )
                return@launch
            }

            if (details.nextWipe == null) {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.following_watching_for_schedule
                        ),
                        duration = Duration.SHORT
                    )
                )
                return@launch
            }

            when (permissionsController.resolveNotificationPermission()) {
                NotificationPermissionResult.GRANTED -> {
                    val armed = details.isSubscribed == true ||
                        runSubscriptionToggle(id = id, subscribed = true, announce = false)
                    // Only promise the alert once it is actually on: a refused
                    // subscription (a hit limit, say) has already said why, and
                    // the follow itself stands either way.
                    if (armed) {
                        snackbarController.sendEvent(
                            SnackbarEvent(
                                message = stringProvider.get(
                                    SharedRes.strings.following_with_alerts
                                ),
                                duration = Duration.SHORT
                            )
                        )
                    }
                }

                NotificationPermissionResult.DENIED_ALWAYS ->
                    permissionsController.openAppSettings()

                NotificationPermissionResult.DENIED -> showNotificationInfo(true)
            }
        }
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(
            SnackbarEvent(message = message, action = null)
        )
    }

    private fun showLimitSnackbar(message: String, limit: AnalyticsEvent.Limit) {
        analytics.log(
            AnalyticsEvent.LimitHit(
                limit = limit,
                isAnonymous = currentUser?.provider?.isAnonymous == true,
            )
        )
        coroutineScope.launch {
            val actionLabel = if (requiresEmailConfirmation()) {
                stringProvider.get(SharedRes.strings.resend)
            } else if (currentUser?.provider?.isAnonymous == true) {
                stringProvider.get(SharedRes.strings.create_new_account)
            } else {
                stringProvider.get(SharedRes.strings.subscription)
            }
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = message,
                    action = SnackbarAction(
                        actionLabel
                    ) {
                        if (requiresEmailConfirmation()) {
                            navigateConfirmEmail()
                        } else {
                            navigateSubscription()
                        }
                    },
                    duration = Duration.LONG
                )
            )
        }
    }

    private fun favouriteLimitMessage(): String {
        return if (currentUser?.provider?.isAnonymous == true) {
            stringProvider.get(SharedRes.strings.anonymous_favourite_limit_reached)
        } else {
            stringProvider.get(SharedRes.strings.favourite_limit_reached)
        }
    }

    private fun notificationLimitMessage(): String {
        return if (currentUser?.provider?.isAnonymous == true) {
            stringProvider.get(SharedRes.strings.anonymous_notification_limit_reached)
        } else {
            stringProvider.get(SharedRes.strings.notification_limit_reached)
        }
    }

    private fun requiresEmailConfirmation(): Boolean {
        return currentUser?.provider?.isPasswordBased == true && !emailConfirmed
    }

    private fun showUnconfirmedSnackbar() {
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(SharedRes.strings.email_not_confirmed),
                    action = SnackbarAction(
                        stringProvider.get(SharedRes.strings.resend)
                    ) { navigateConfirmEmail() }
                )
            )
        }
    }


    private fun observeServerDetails(serverId: Long): Job {
        serverDetailsJob?.cancel()
        changeIsLoading(true)
        return getServerDetailsUseCase(serverId)
            .map { it?.toUiModel(stringProvider) }
            .flowOn(Dispatchers.Default)
            .onEach { mappedDetails ->
                updateDetails(mappedDetails)
                changeIsLoading(false)
                if (mappedDetails != null && !browseReported) {
                    browseReported = true
                    analytics.log(AnalyticsEvent.ServerViewed(serverId))
                    reviewPromptCoordinator.onPositiveInteraction(ReviewTrigger.CONTENT_BROWSED)
                }
            }
            .catchAndLog { e ->
                changeIsLoading(false)
                showErrorSnackbar(
                    e.toUserMessage(stringProvider)
                        ?: stringProvider.get(SharedRes.strings.error_fetching_server_data)
                )
            }
            .launchIn(coroutineScope)
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                _state.update { it.copy(isConnected = connected) }
            }
            .launchIn(coroutineScope)
    }

    private fun updateDetails(details: ServerInfoUi?) {
        _state.update {
            it.copy(
                details = details,
                sections = details.toSections()
            )
        }
    }

    private fun changeIsLoading(loading: Boolean) {
        _state.update {
            it.copy(
                isLoading = loading
            )
        }
    }


    private fun ServerInfoUi?.toSections(): ServerDetailsSectionsUi {
        this ?: return ServerDetailsSectionsUi()
        val generalInfo = toGeneralInfoSection()
        val settings = toSettingsSection()
        val mapInfo = toMapInfoSection()
        return ServerDetailsSectionsUi(
            generalInfo = generalInfo.takeIf { it.hasContent() },
            settings = settings.takeIf { it.cells.isNotEmpty() },
            description = toDescriptionSection(),
            mapInfo = mapInfo.takeIf { it.hasContent() }
        )
    }

    private fun ServerInfoUi.toGeneralInfoSection(): ServerGeneralInfoSectionUi {
        val cells = buildList {
            ranking?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.ranking),
                        value = it.toString()
                    )
                )
            }
            serverStatus?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.status),
                        value = it.name,
                        tone = if (it == ServerStatus.ONLINE) {
                            ServerDetailValueTone.SUCCESS
                        } else {
                            ServerDetailValueTone.ERROR
                        }
                    )
                )
            }
            serverFlag?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.country),
                        value = it.displayName,
                        flag = Flag.fromDisplayName(it.displayName)
                    )
                )
            }
            // Fetched from the API and persisted since forever, but never
            // rendered anywhere - the only "region" in the UI was the filter.
            region?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.region),
                        value = it.displayName(stringProvider)
                    )
                )
            }
            averageFps?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.average_fps),
                        value = it.toString()
                    )
                )
            }
            lastWipe?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.last_wipe),
                        value = it
                    )
                )
            }
            nextWipe?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.next_wipe),
                        value = it
                    )
                )
            }
            nextMapWipe?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.next_map_wipe),
                        value = it
                    )
                )
            }
            pve?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.pve),
                        value = if (it) {
                            stringProvider.get(SharedRes.strings.true_str)
                        } else {
                            stringProvider.get(SharedRes.strings.no)
                        }
                    )
                )
            }
            isOfficial?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.official),
                        value = if (it) {
                            stringProvider.get(SharedRes.strings.true_str)
                        } else {
                            stringProvider.get(SharedRes.strings.false_str)
                        }
                    )
                )
            }
            isPremium?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.premium),
                        value = if (it) {
                            stringProvider.get(SharedRes.strings.true_str)
                        } else {
                            stringProvider.get(SharedRes.strings.false_str)
                        }
                    )
                )
            }
        }

        return ServerGeneralInfoSectionUi(
            title = stringProvider.get(SharedRes.strings.general_info),
            headerImage = headerImage,
            cells = cells.toImmutableList(),
            ipAddress = serverIp,
            website = website?.takeIf { it.isNotBlank() }?.let {
                ServerLinkUi(
                    label = stringProvider.get(SharedRes.strings.website),
                    website = it
                )
            }
        )
    }

    private fun ServerInfoUi.toSettingsSection(): ServerDetailSectionUi {
        val cells = buildList {
            maxGroup?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.group_limit),
                        value = if (it == 999999L) {
                            stringProvider.get(SharedRes.strings.none)
                        } else {
                            it.toString()
                        }
                    )
                )
            }
            blueprints?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.blueprints),
                        value = if (it) {
                            stringProvider.get(SharedRes.strings.enabled)
                        } else {
                            stringProvider.get(SharedRes.strings.disabled)
                        }
                    )
                )
            }
            kits?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.kits),
                        value = if (it) {
                            stringProvider.get(SharedRes.strings.yes)
                        } else {
                            stringProvider.get(SharedRes.strings.no_kits)
                        }
                    )
                )
            }
            decay?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.decay),
                        value = formatServerPercent(it)
                    )
                )
            }
            upkeep?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.upkeep),
                        value = formatServerPercent(it)
                    )
                )
            }
            rates?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.rates),
                        value = it.toString()
                    )
                )
            }
        }
        return ServerDetailSectionUi(
            title = stringProvider.get(SharedRes.strings.settings),
            cells = cells.toImmutableList()
        )
    }

    private fun ServerInfoUi.toDescriptionSection(): ServerDescriptionSectionUi? {
        val html = description?.takeIf { it.isNotBlank() } ?: return null
        return ServerDescriptionSectionUi(
            title = stringProvider.get(SharedRes.strings.description),
            html = html
        )
    }

    private fun ServerInfoUi.toMapInfoSection(): ServerMapInfoSectionUi {
        val cells = buildList {
            seed?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.seed),
                        value = it.toString()
                    )
                )
            }
            mapSize?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.map_size),
                        value = it.toString()
                    )
                )
            }
            mapName?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.map_name),
                        value = it.displayName
                    )
                )
            }
            monuments?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.monuments),
                        value = it.toString()
                    )
                )
            }
        }
        return ServerMapInfoSectionUi(
            title = stringProvider.get(SharedRes.strings.map_information),
            cells = cells.toImmutableList(),
            mapUrl = mapUrl?.takeIf { it.isNotBlank() }?.let {
                val label = stringProvider.get(
                    SharedRes.strings.additional_information_available_at
                )
                ServerLinkUi(
                    label = label,
                    website = it,
                    alias = stringProvider.get(SharedRes.strings.rustmaps)
                )
            },
            mapImage = mapImage
        )
    }

    private fun formatServerPercent(value: Float): String {
        return "${(value * 100f).roundToInt()}%"
    }

    private fun ServerGeneralInfoSectionUi.hasContent(): Boolean {
        return headerImage != null ||
            cells.isNotEmpty() ||
            ipAddress != null ||
            website != null
    }

    private fun ServerMapInfoSectionUi.hasContent(): Boolean {
        return cells.isNotEmpty() ||
            mapUrl != null ||
            mapImage != null
    }
}
