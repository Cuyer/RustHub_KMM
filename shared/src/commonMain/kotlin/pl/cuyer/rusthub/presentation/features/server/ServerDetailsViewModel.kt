package pl.cuyer.rusthub.presentation.features.server

import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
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
import pl.cuyer.rusthub.add_widget
import pl.cuyer.rusthub.additional_information_available_at
import pl.cuyer.rusthub.anonymous_favourite_limit_reached
import pl.cuyer.rusthub.anonymous_notification_limit_reached
import pl.cuyer.rusthub.average_fps
import pl.cuyer.rusthub.blueprints
import pl.cuyer.rusthub.country
import pl.cuyer.rusthub.cycle
import pl.cuyer.rusthub.decay
import pl.cuyer.rusthub.description
import pl.cuyer.rusthub.disabled
import pl.cuyer.rusthub.email_not_confirmed
import pl.cuyer.rusthub.enabled
import pl.cuyer.rusthub.error_fetching_server_data
import pl.cuyer.rusthub.false_str
import pl.cuyer.rusthub.favourite_limit_reached
import pl.cuyer.rusthub.following_alerts_off
import pl.cuyer.rusthub.general_info
import pl.cuyer.rusthub.group_limit
import pl.cuyer.rusthub.kits
import pl.cuyer.rusthub.last_wipe
import pl.cuyer.rusthub.map_information
import pl.cuyer.rusthub.map_name
import pl.cuyer.rusthub.map_size
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.next_map_wipe
import pl.cuyer.rusthub.next_wipe
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.no_kits
import pl.cuyer.rusthub.none
import pl.cuyer.rusthub.notification_limit_reached
import pl.cuyer.rusthub.notifications_blocked_open_settings
import pl.cuyer.rusthub.official
import pl.cuyer.rusthub.offline
import pl.cuyer.rusthub.online
import pl.cuyer.rusthub.players
import pl.cuyer.rusthub.verified
import pl.cuyer.rusthub.pve
import pl.cuyer.rusthub.ranking
import pl.cuyer.rusthub.rates
import pl.cuyer.rusthub.region
import pl.cuyer.rusthub.resend
import pl.cuyer.rusthub.rustmaps
import pl.cuyer.rusthub.saved_to_clipboard
import pl.cuyer.rusthub.seed
import pl.cuyer.rusthub.server_address
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.status
import pl.cuyer.rusthub.true_str
import pl.cuyer.rusthub.turn_on
import pl.cuyer.rusthub.upkeep
import pl.cuyer.rusthub.website
import pl.cuyer.rusthub.widget_offer
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.usecase.GetServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.presentation.model.ServerInfoUi
import pl.cuyer.rusthub.presentation.model.toUi
import pl.cuyer.rusthub.presentation.model.formatWipeCountdown
import pl.cuyer.rusthub.presentation.model.formatWipeDate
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
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.toUserMessage
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class)
class ServerDetailsViewModel(
    private val clipboardHandler: ClipboardHandler,
    private val snackbarController: SnackbarController,
    private val shareHandler: ShareHandler,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val getServerDetailsUseCase: GetServerDetailsUseCase,
    private val followServerCoordinator: FollowServerCoordinator,
    private val forceWipeReminderCoordinator: ForceWipeReminderCoordinator,
    private val getUserUseCase: GetUserUseCase,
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
            ServerDetailsAction.OnAcceptWipeAlertPrompt -> acceptWipeAlertPrompt()
            ServerDetailsAction.OnDismissWipeAlertPrompt -> dismissWipeAlertPrompt()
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
            val outcome = followServerCoordinator.setFavourite(
                serverId = id,
                serverName = state.value.serverName ?: "",
                add = add,
            )
            if (outcome is ToggleOutcome.Succeeded) {
                serverDetailsJob = observeServerDetails(id)
            }
            (outcome as? ToggleOutcome.LimitReached)?.let { announceLimit(it.limit) }
        }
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

    private fun showMapDialog(show: Boolean) {
        _state.update {
            it.copy(
                showMap = show
            )
        }
    }

    // ---- The first-follow sheet ---------------------------------------------

    private fun acceptWipeAlertPrompt() {
        val prompt = _state.value.wipeAlertPrompt ?: return
        _state.update { it.copy(wipeAlertPrompt = null) }
        subscriptionJob?.cancel()
        subscriptionJob = coroutineScope.launch {
            when (val result = followServerCoordinator.acceptWipeAlertPrompt(prompt)) {
                is WipeAlertPromptResult.Allowed -> {
                    result.limitReached?.let { announceLimit(it) }
                    // The alert half may have just been stored; re-read so the
                    // bell state the screen shows is the one that landed.
                    serverDetailsJob = observeServerDetails(prompt.serverId)
                    // See ServerViewModel: the confirmation gets its moment first.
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

    /** The prompt for this server, rebuilt from what the screen knows right now. */
    private fun currentWipeAlertPrompt(id: Long): WipeAlertPrompt = WipeAlertPrompt(
        serverId = id,
        serverName = state.value.serverName.orEmpty(),
        isSubscribed = state.value.details?.isSubscribed,
        // Only nextWipe: the server stopped emitting next_map_wipe, so
        // nextMapWipe is permanently null and testing it never changed the
        // outcome.
        hasWipeSchedule = state.value.details?.nextWipe != null,
    )

    /**
     * The follow stands, alerts do not: said once, with the sheet as the
     * action. Never a dialog - a snackbar is the one surface that can be
     * ignored without answering.
     */
    private fun announceAlertsOff(prompt: WipeAlertPrompt) {
        sendSnackbar(
            message = stringProvider.get(SharedRes.strings.following_alerts_off),
            actionText = stringProvider.get(SharedRes.strings.turn_on),
            action = { _state.update { it.copy(wipeAlertPrompt = prompt) } },
        )
    }

    private fun announceNotificationsBlocked() {
        sendSnackbar(
            message = stringProvider.get(SharedRes.strings.notifications_blocked_open_settings),
            actionText = stringProvider.get(SharedRes.strings.settings),
            action = { followServerCoordinator.openSystemSettings() },
        )
    }

    /** The one-time home-screen widget offer; see ServerViewModel for the rationale. */
    private suspend fun offerWidgetOnce() {
        if (!forceWipeReminderCoordinator.shouldOfferWidget()) return
        forceWipeReminderCoordinator.markWidgetOffered()
        sendSnackbar(
            message = stringProvider.get(SharedRes.strings.widget_offer),
            actionText = stringProvider.get(SharedRes.strings.add_widget),
            action = { forceWipeReminderCoordinator.requestWidgetPin() },
        )
    }

    private fun sendSnackbar(message: String, actionText: String, action: () -> Unit) {
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = message,
                    action = SnackbarAction(name = actionText, action = action),
                    duration = Duration.LONG,
                )
            )
        }
    }

    /**
     * The merged bookmark-and-alert control.
     *
     * The rules themselves live in [FollowServerCoordinator], because the rows
     * in the server list drive the same control and the two must not drift.
     * What is left here is the part only this screen can do: the confirmation
     * gate, refreshing the details it is showing, and an upsell that navigates
     * back to this server.
     */
    private fun handleFollowAction() {
        val id = state.value.serverId ?: return
        val details = state.value.details ?: return

        if (requiresEmailConfirmation()) {
            showUnconfirmedSnackbar()
            return
        }

        toggleJob?.cancel()
        toggleJob = coroutineScope.launch {
            applyFollowOutcome(
                id = id,
                outcome = followServerCoordinator.toggleFollow(
                    FollowRequest(
                        serverId = id,
                        serverName = state.value.serverName ?: "",
                        isFollowing = details.isFavorite == true,
                        isSubscribed = details.isSubscribed == true,
                        hasWipeSchedule = details.nextWipe != null,
                    )
                )
            )
        }
    }

    private fun applyFollowOutcome(id: Long, outcome: FollowOutcome) {
        if (outcome.changed) serverDetailsJob = observeServerDetails(id)
        outcome.limitReached?.let { announceLimit(it) }
        outcome.wipeAlertPrompt?.let { prompt ->
            _state.update { it.copy(wipeAlertPrompt = prompt) }
        }
        if (outcome.alertsOff) announceAlertsOff(currentWipeAlertPrompt(id))
    }

    private fun announceLimit(limit: AnalyticsEvent.Limit) {
        showLimitSnackbar(
            message = when (limit) {
                AnalyticsEvent.Limit.NOTIFICATION -> notificationLimitMessage()
                else -> favouriteLimitMessage()
            },
            limit = limit,
        )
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
            // An unconfirmed email genuinely blocks the action, so that case
            // keeps its Resend button. The follow ceiling does not: the server
            // applies the same limit to everyone, so neither Pro nor an
            // account raises it, and offering the paywall would sell something
            // Pro does not do. The message already says what resolves it.
            val confirmationPending = requiresEmailConfirmation()
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = message,
                    action = if (confirmationPending) {
                        SnackbarAction(stringProvider.get(SharedRes.strings.resend)) {
                            navigateConfirmEmail()
                        }
                    } else {
                        null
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


    /**
     * The rating goodwill for a browse is credited when the screen is LEFT,
     * not when its content landed: the ask it may earn then appears over the
     * list the reader returned to, a natural stopping point, never over the
     * server they came to read. Only a screen whose details actually showed
     * counts, and `onCleared` is the pop (the entry-scoped ViewModel store).
     */
    override fun onCleared() {
        if (browseReported) {
            reviewPromptCoordinator.noteInteraction(ReviewTrigger.CONTENT_BROWSED)
        }
        super.onCleared()
    }

    private fun observeServerDetails(serverId: Long): Job {
        serverDetailsJob?.cancel()
        changeIsLoading(true)
        return getServerDetailsUseCase(serverId)
            // The presentation-layer mapper, which lives beside ServerInfoUi and is the only one
            // that carries nextWipeAt. `domain.model.toUiModel` is a byte-identical duplicate of
            // it that predates the split and builds a presentation model from the domain package.
            .map { it?.toUi(stringProvider) }
            .flowOn(Dispatchers.Default)
            .onEach { mappedDetails ->
                updateDetails(mappedDetails)
                changeIsLoading(false)
                if (mappedDetails != null && !browseReported) {
                    browseReported = true
                    analytics.log(AnalyticsEvent.ServerViewed(serverId))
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
        // Built first: whatever the hero promotes is dropped from the grid below it, so the page
        // never states the same fact twice at the same weight.
        val wipeHero = toWipeHero().takeIf { it.hasContent() }
        val generalInfo = toGeneralInfoSection(
            skipNextWipe = wipeHero?.wipeValue != null,
            skipStatus = wipeHero?.statusLabel != null,
        )
        val settings = toSettingsSection()
        val mapInfo = toMapInfoSection()
        return ServerDetailsSectionsUi(
            wipeHero = wipeHero,
            generalInfo = generalInfo.takeIf { it.hasContent() },
            settings = settings.takeIf { it.cells.isNotEmpty() },
            description = toDescriptionSection(),
            mapInfo = mapInfo.takeIf { it.hasContent() }
        )
    }

    /**
     * The wipe hero: next wipe and player count, pre-formatted.
     *
     * The countdown and the date are taken apart rather than reusing the combined `nextWipe`
     * string, because the hero shows the countdown as its figure and the date as its caption.
     */
    private fun ServerInfoUi.toWipeHero(): ServerWipeHeroUi {
        val nextWipeAt = this.nextWipeAt
        val players = playerCount?.let { count ->
            serverCapacity?.let { capacity -> "$count/$capacity" } ?: count.toString()
        }
        return ServerWipeHeroUi(
            wipeLabel = stringProvider.get(SharedRes.strings.next_wipe),
            wipeValue = nextWipeAt?.let { formatWipeCountdown(it, stringProvider) },
            wipeDate = nextWipeAt?.let { formatWipeDate(it) },
            isWipeImminent = nextWipeAt?.isWithinLastDay() == true,
            playersLabel = stringProvider.get(SharedRes.strings.players),
            playersValue = players,
            statusLabel = players?.let { serverStatus?.toStatusLabel() },
            statusTone = serverStatus.toTone(),
            cycleLabel = stringProvider.get(SharedRes.strings.cycle),
            cycleProgress = cycleProgress(),
        )
    }

    private fun ServerStatus.toStatusLabel(): String = when (this) {
        ServerStatus.ONLINE -> stringProvider.get(SharedRes.strings.online)
        ServerStatus.OFFLINE -> stringProvider.get(SharedRes.strings.offline)
    }

    private fun ServerStatus?.toTone(): ServerDetailValueTone = when (this) {
        ServerStatus.ONLINE -> ServerDetailValueTone.SUCCESS
        ServerStatus.OFFLINE -> ServerDetailValueTone.ERROR
        null -> ServerDetailValueTone.DEFAULT
    }

    /**
     * How far the current wipe cycle has run, `0f..1f`.
     *
     * Measured against the real pair of wipes surrounding today whenever the API gives both ends,
     * because a cycle is nominal - a "weekly" server can wipe a day late. `cycle` (a length in
     * days, the same value the list rows print) is the fallback for servers the API knows a
     * schedule for but no concrete next wipe.
     */
    private fun ServerInfoUi.cycleProgress(): Float? {
        val lastWipe = wipe ?: return null
        val cycleLength = nextWipeAt?.let { it - lastWipe }
            ?: cycle?.takeIf { it > 0.0 }?.days
            ?: return null
        if (!cycleLength.isPositive()) return null
        val elapsed = Clock.System.now() - lastWipe
        if (elapsed.isNegative()) return 0f
        return (elapsed / cycleLength).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Inside the final day before the wipe. The same window `ForceWipeUi.isImminent` uses, so the
     * force-wipe banner on the list and this hero escalate together rather than at two thresholds.
     */
    private fun Instant.isWithinLastDay(): Boolean {
        val remaining = this - Clock.System.now()
        return !remaining.isNegative() && remaining <= 1.days
    }

    private fun ServerGeneralInfoSectionUi.hasContent(): Boolean {
        return headerImage != null ||
            cells.isNotEmpty() ||
            ipAddress != null ||
            website != null
    }

    private fun ServerInfoUi.toGeneralInfoSection(
        skipNextWipe: Boolean,
        skipStatus: Boolean,
    ): ServerGeneralInfoSectionUi {
        val cells = buildList {
            ranking?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.ranking),
                        value = it.toString()
                    )
                )
            }
            serverStatus?.takeIf { !skipStatus }?.let {
                add(
                    ServerDetailCellUi(
                        label = stringProvider.get(SharedRes.strings.status),
                        value = it.toStatusLabel(),
                        tone = it.toTone()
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
            nextWipe?.takeIf { !skipNextWipe }?.let {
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
                        label = stringProvider.get(SharedRes.strings.verified),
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

    private fun ServerMapInfoSectionUi.hasContent(): Boolean {
        return cells.isNotEmpty() ||
            mapUrl != null ||
            mapImage != null
    }
}
