package pl.cuyer.rusthub.presentation.features.settings

import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.ads_consent_error
import pl.cuyer.rusthub.connect_manage_subscription
import pl.cuyer.rusthub.email_not_confirmed
import pl.cuyer.rusthub.fetch_user_error
import pl.cuyer.rusthub.force_wipe_reminders_permission_required
import pl.cuyer.rusthub.logout_error
import pl.cuyer.rusthub.remove_ads_granted
import pl.cuyer.rusthub.remove_ads_granted_grace
import pl.cuyer.rusthub.resend
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.subscription_disabled
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.presentation.model.AnonymousAccountStatus
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isSocial
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.presentation.features.server.ForceWipeReminderCoordinator
import pl.cuyer.rusthub.presentation.features.server.ForceWipeReminderOutcome
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LogoutUserUseCase
import pl.cuyer.rusthub.domain.usecase.SetDynamicColorPreferenceUseCase
import pl.cuyer.rusthub.domain.usecase.SetThemeConfigUseCase
import pl.cuyer.rusthub.domain.usecase.SetForceWipeRemindersUseCase
import pl.cuyer.rusthub.domain.usecase.SetUseSystemColorsPreferenceUseCase
import pl.cuyer.rusthub.presentation.navigation.About
import pl.cuyer.rusthub.presentation.navigation.ChangePassword
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.DeleteAccount
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.presentation.snackbar.SnackbarType
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.AuthLogoutLogger
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.MonumentsScheduler
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.util.RemoveAdsAdChain
import pl.cuyer.rusthub.util.RemoveAdsGrant
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.SystemDarkThemeObserver
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.formatExpiration
import pl.cuyer.rusthub.util.formatLocalDateTime
import pl.cuyer.rusthub.util.toUserMessage
import pl.cuyer.rusthub.util.updateAppLanguage
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class SettingsViewModel(
    private val logoutUserUseCase: LogoutUserUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
    private val setThemeConfigUseCase: SetThemeConfigUseCase,
    private val setDynamicColorPreferenceUseCase: SetDynamicColorPreferenceUseCase,
    private val setUseSystemColorsPreferenceUseCase: SetUseSystemColorsPreferenceUseCase,
    private val setForceWipeRemindersUseCase: SetForceWipeRemindersUseCase,
    private val forceWipeReminderCoordinator: ForceWipeReminderCoordinator,
    private val permissionsController: PermissionsController,
    private val googleAuthClient: GoogleAuthClient,
    private val vkAuthClient: VkAuthClient,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val systemDarkThemeObserver: SystemDarkThemeObserver,
    private val monumentsScheduler: MonumentsScheduler,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
    private val monumentSyncDataSource: MonumentSyncDataSource,
    private val userEventController: UserEventController,
    private val remoteConfig: RemoteConfig,
    private val connectivityObserver: ConnectivityObserver,
    private val adsSessionCoordinator: AdsSessionCoordinator,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val removeAdsAdChain: RemoveAdsAdChain,
) : BaseViewModel() {

    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private var logoutJob: Job? = null
    private var emailConfirmed: Boolean = true
    private var subscriptionJob: Job? = null
    private var adsEntitlementJob: Job? = null
    private var userJob: Job? = null
    private var preferencesJob: Job? = null
    private var connectivityJob: Job? = null
    private var adsSessionJob: Job? = null
    private var suppressionCountdownJob: Job? = null
    private var forceWipeRemindersJob: Job? = null
    private var forceWipeReconcileJob: Job? = null

    /**
     * Set when the opt-in was interrupted by a trip to system settings, so the
     * next resume can finish it instead of making the user toggle again.
     */
    private var awaitingNotificationPermission = false
    private val _state = MutableStateFlow(SettingsState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    init {
        _state.update {
            it.copy(isWidgetSupported = forceWipeReminderCoordinator.isWidgetSupported)
        }
        observeUser()
        observeAdsEntitlement()
        observePreferences()
        observeConnectivity()
        observeAdsSession()
        observeAdSuppression()
    }

    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.OnChangePasswordClick -> navigateChangePassword()
            SettingsAction.OnNotificationsClick -> permissionsController.openAppSettings()
            SettingsAction.OnLogout -> logout()
            SettingsAction.OnSubscriptionClick -> {
                if (!emailConfirmed) {
                    showUnconfirmedSnackbar()
                } else if (!state.value.isConnected) {
                    showErrorSnackbar(stringProvider.get(SharedRes.strings.connect_manage_subscription))
                } else if (!remoteConfig.getBoolean(RemoteConfigKeys.FEATURE_SUBSCRIPTION_ENABLED)) {
                    showErrorSnackbar(stringProvider.get(SharedRes.strings.subscription_disabled))
                } else {
                    navigateSubscription()
                }
            }
            SettingsAction.OnDismissSubscriptionDialog -> Unit
            SettingsAction.OnSubscribe -> Unit
            SettingsAction.OnPrivacyPolicy -> openPrivacyPolicy()
            SettingsAction.OnTerms -> openTerms()
            is SettingsAction.OnManagePrivacy -> showPrivacyOptionsForm(action.activity)
            SettingsAction.OnAbout -> navigateAbout()
            SettingsAction.OnDeleteAccount -> navigateDeleteAccount()
            SettingsAction.OnUpgradeAccount -> navigateUpgrade()
            SettingsAction.OnResume -> {
                refreshSubscription()
                adsSessionCoordinator.refreshStatus(source = "settings_resume")
                reconcileForceWipeReminders()
            }
            is SettingsAction.OnThemeChange -> setTheme(action.theme)
            is SettingsAction.OnDynamicColorsChange -> setDynamicColors(action.enabled)
            is SettingsAction.OnUseSystemColorsChange -> setUseSystemColors(action.enabled)
            is SettingsAction.OnForceWipeRemindersChange ->
                setForceWipeReminders(action.enabled)
            SettingsAction.OnAddWidgetClick -> forceWipeReminderCoordinator.requestWidgetPin()
            is SettingsAction.OnLanguageChange -> changeLanguage(action.language)
            is SettingsAction.OnWatchRewardedAd -> watchRewardedAd(action.activity)
        }
    }

    private fun navigateChangePassword() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(ChangePassword))
        }
    }

    private fun navigateUpgrade() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(UpgradeAccount()))
        }
    }

    private fun observePreferences() {
        preferencesJob?.cancel()

        preferencesJob = getUserPreferencesUseCase()
            .combine(systemDarkThemeObserver.isSystemDarkTheme) { prefs, systemDark ->
                val theme = if (prefs.useSystemColors) {
                    if (systemDark) Theme.DARK else Theme.LIGHT
                } else {
                    when (prefs.themeConfig) {
                        Theme.SYSTEM -> if (systemDark) Theme.DARK else Theme.LIGHT
                        else -> prefs.themeConfig
                    }
                }
                prefs to theme
            }
            .onEach { (prefs, theme) ->
                _state.update {
                    it.copy(
                        theme = theme,
                        dynamicColors = prefs.useDynamicColor,
                        useSystemColors = prefs.useSystemColors,
                        forceWipeReminders = prefs.forceWipeReminders,
                    )
                }
            }
            .launchIn(coroutineScope)
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                val wasDisconnected = state.value.isConnected.not() && connected
                _state.update { it.copy(isConnected = connected) }
                if (wasDisconnected) refreshSubscription()
            }
            .launchIn(coroutineScope)
    }

    private fun observeAdsSession() {
        adsSessionJob?.cancel()

        adsSessionJob = adsSessionCoordinator.state
            .onEach { eligibilityState ->
                _state.update {
                    it.copy(
                        isPrivacyOptionsRequired = eligibilityState.isPrivacyOptionsRequired,
                    )
                }
            }
            .launchIn(coroutineScope)
    }

    private fun observeUser() {
        userJob?.cancel()

        userJob = getUserUseCase()
            .onEach { user ->
                if (_state.value.isLoggingOut) return@onEach
                _state.update { it.copy(currentUser = user) }
                updateUser(user, state.value.currentSubscription)
            }
            .launchIn(coroutineScope)
    }

    /**
     * Renders the account card. [subscription] is RevenueCat's snapshot and is
     * used for *plan detail only* — which plan, when it renews, what the store
     * calls its state. It deliberately does not decide entitlement.
     *
     * Entitlement is [User.subscribed], the backend's answer. This used to
     * read `subscription.grantsAdFreeAccess()` and then persist that verdict
     * through `SetSubscribedUseCase`, which was actively destructive: the
     * first emission of `observeUser()` always carries a null subscription,
     * `grantsAdFreeAccess()` on null is false, so merely *opening Settings*
     * overwrote the server's answer with `subscribed = false` — and the local
     * row is what every gate and the ad suppression read. Nothing here writes
     * the flag any more; only a `/me` payload may.
     */
    private fun updateUser(user: User?, subscription: ActiveSubscription?) {
        emailConfirmed = user?.emailConfirmed == true
        val subscribed = user?.subscribed == true
        _state.update { current ->
            // Read from what the server said about the account, not from the access
            // token's `exp`. Those coincided only because both were minted from the
            // same config value, and stopped coinciding the moment a follow made the
            // account permanent - after which the old code counted down forever
            // toward a deletion that would never happen.
            val anonymousAccountStatus = when {
                user == null || !user.provider.isAnonymous -> AnonymousAccountStatus.Unknown
                user.accountDurability == AccountDurability.Permanent ->
                    AnonymousAccountStatus.Permanent
                user.accountDurability == AccountDurability.Expiring -> {
                    val remaining = user.anonymousExpiresAt?.minus(Clock.System.now())
                    if (remaining != null && remaining.isPositive()) {
                        AnonymousAccountStatus.ExpiresIn(
                            formatExpiration(remaining, stringProvider)
                        )
                    } else {
                        AnonymousAccountStatus.Unknown
                    }
                }
                else -> AnonymousAccountStatus.Unknown
            }
            val planExpiration = subscription?.expiration?.let {
                formatLocalDateTime(it.toLocalDateTime(TimeZone.currentSystemDefault()))
            }
            current.copy(
                username = if (user?.provider?.isSocial == true) {
                    user.username.substringBefore("-")
                } else {
                    user?.username
                },
                provider = user?.provider,
                subscribed = subscribed,
                currentPlan = subscription?.plan,
                subscriptionExpiration = planExpiration,
                subscriptionStatus = subscription?.state?.displayName(stringProvider),
                anonymousAccountStatus = anonymousAccountStatus,
                isLoading = current.isLoading,
                currentSubscription = subscription,
                currentUser = user,
                // The only writer. A guest has no credential to sign back in with,
                // so logging out would strand the account rather than end a session.
                canLogout = user != null && !user.provider.isAnonymous
            )
        }
    }

    private fun logout() {
        // Fail closed, and guard here rather than only in the UI: this covers iOS and
        // any other path that can dispatch OnLogout without going through the button.
        val provider = state.value.currentUser?.provider ?: run {
            AuthLogoutLogger.debug("settings.logout.blocked_unknown_provider")
            return
        }
        if (provider.isAnonymous) {
            // Not a refusal - a redirect to the action the user actually wants. Delete
            // releases Play purchases and the RevenueCat identity; logout would leave
            // both orphaned on a row nobody can ever sign into again.
            AuthLogoutLogger.debug("settings.logout.redirected_to_delete_for_guest")
            navigateDeleteAccount()
            return
        }
        AuthLogoutLogger.debug(
            event = "settings.logout.action",
            details = "hadActiveJob=${logoutJob?.isActive == true} " +
                AuthLogoutLogger.userSnapshot(state.value.currentUser)
        )
        logoutJob?.cancel()
        logoutJob = coroutineScope.launch {
            AuthLogoutLogger.debug("settings.logout.job_start")
            updateLoggingOut(true)
            logoutUserUseCase()
                .catchAndLog { e ->
                    AuthLogoutLogger.warn(
                        event = "settings.logout.flow_exception",
                        details = AuthLogoutLogger.throwableSummary(e),
                        throwable = e
                    )
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            AuthLogoutLogger.debug(
                                event = "settings.logout.result_success",
                                details = "provider=${state.value.provider}"
                            )
                            when (state.value.provider) {
                                AuthProvider.GOOGLE -> {
                                    AuthLogoutLogger.debug("settings.logout.google_signout_start")
                                    googleAuthClient.signOut()
                                    AuthLogoutLogger.debug("settings.logout.google_signout_done")
                                }
                                AuthProvider.VK -> {
                                    AuthLogoutLogger.debug("settings.logout.vk_signout_start")
                                    vkAuthClient.signOut()
                                    AuthLogoutLogger.debug("settings.logout.vk_signout_done")
                                }
                                else -> Unit
                            }
                            adsEntitlementCoordinator.markResolved(isSubscribed = false)
                            AuthLogoutLogger.debug("settings.logout.user_event_logged_out_send")
                            userEventController.sendEvent(UserEvent.LoggedOut)
                        }

                        is Result.Error -> {
                            AuthLogoutLogger.warn(
                                event = "settings.logout.result_error",
                                details = AuthLogoutLogger.throwableSummary(result.exception),
                                throwable = result.exception
                            )
                            showErrorSnackbar(stringProvider.get(SharedRes.strings.logout_error))
                        }

                    }
                }
            updateLoggingOut(false)
            AuthLogoutLogger.debug("settings.logout.job_done")
        }
    }

    private fun updateLoggingOut(loading: Boolean) {
        _state.update { it.copy(isLoggingOut = loading) }
    }

    private fun updateLoading(isLoading: Boolean) {
        _state.update { it.copy(isLoading = isLoading) }
    }

    private fun setTheme(theme: Theme) {
        coroutineScope.launch { setThemeConfigUseCase(theme) }
    }

    private fun setDynamicColors(enabled: Boolean) {
        coroutineScope.launch { setDynamicColorPreferenceUseCase(enabled) }
    }

    /**
     * Reminders are delivered over FCM, so joining the topic is pointless while
     * the OS drops the notification — the switch would claim an alert the user
     * never gets. The preference is only persisted once the permission is
     * actually granted; until then the switch stays off on its own, because it
     * renders straight from the stored preference.
     *
     * Both directions go through [ForceWipeReminderCoordinator], the policy the
     * bell on the countdown card uses, which is also what logs the switch as
     * `force_wipe_reminder_changed` with source `settings`.
     */
    private fun setForceWipeReminders(enabled: Boolean) {
        forceWipeRemindersJob?.cancel()
        forceWipeReconcileJob?.cancel()
        forceWipeRemindersJob = coroutineScope.launch {
            if (!enabled) {
                awaitingNotificationPermission = false
                forceWipeReminderCoordinator.disable(AnalyticsEvent.SOURCE_SETTINGS)
                return@launch
            }
            when (forceWipeReminderCoordinator.enable(AnalyticsEvent.SOURCE_SETTINGS)) {
                ForceWipeReminderOutcome.Enabled -> Unit
                // Only system settings can flip this back, so point the user
                // there rather than asking again.
                ForceWipeReminderOutcome.Blocked -> showAppSettingsSnackbar()
                ForceWipeReminderOutcome.Declined -> showNotificationPermissionSnackbar()
            }
        }
    }

    /**
     * Notification access can change while the app is backgrounded: the user may
     * have just granted it after being sent to system settings, or revoked it
     * long after opting in. Either way the stored preference has to follow, or
     * the topic subscription outlives the ability to show anything.
     *
     * Written through the use case rather than [ForceWipeReminderCoordinator] on
     * purpose: both branches follow a permission change made in system settings,
     * not a choice made on the switch, so neither is logged as
     * `force_wipe_reminder_changed`.
     */
    private fun reconcileForceWipeReminders() {
        // The system permission dialog pauses the host activity, so a resume can
        // land while the opt-in is still suspended waiting for its result — that
        // flow already knows the answer, so let it finish untouched.
        if (forceWipeRemindersJob?.isActive == true) return
        forceWipeReconcileJob?.cancel()
        forceWipeReconcileJob = coroutineScope.launch {
            val granted = permissionsController
                .isPermissionGranted(Permission.REMOTE_NOTIFICATION)
            val wasAwaitingPermission = awaitingNotificationPermission
            awaitingNotificationPermission = false
            val enabled = getUserPreferencesUseCase().first().forceWipeReminders
            when {
                wasAwaitingPermission && granted && !enabled ->
                    setForceWipeRemindersUseCase(true)

                // Correct the state, but say nothing. The user did not ask for
                // anything here — they revoked notifications in system settings
                // and merely opened this screen — so a snackbar arrives
                // unprompted, explaining a switch they were not looking at. The
                // switch itself renders from the preference, so it visibly
                // turns off, which is the honest signal. If they want it back
                // they flip it, and the opt-in path explains itself then.
                enabled && !granted -> setForceWipeRemindersUseCase(false)
            }
        }
    }

    private suspend fun showNotificationPermissionSnackbar() {
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(
                    SharedRes.strings.force_wipe_reminders_permission_required
                ),
                duration = Duration.LONG,
                type = SnackbarType.LongText,
            )
        )
    }

    private suspend fun showAppSettingsSnackbar() {
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(
                    SharedRes.strings.force_wipe_reminders_permission_required
                ),
                action = SnackbarAction(stringProvider.get(SharedRes.strings.settings)) {
                    // Armed only once the user actually leaves for system
                    // settings, so a dismissed snackbar can't silently opt them
                    // in on some unrelated later resume.
                    awaitingNotificationPermission = true
                    permissionsController.openAppSettings()
                },
                duration = Duration.LONG,
                type = SnackbarType.LongText,
            )
        )
    }

    private fun setUseSystemColors(enabled: Boolean) {
        coroutineScope.launch { setUseSystemColorsPreferenceUseCase(enabled) }
    }

    /**
     * Loads *plan detail* — which plan, when it renews, what the store calls
     * its state — from RevenueCat. It no longer decides ad entitlement; see
     * [observeAdsEntitlement] for why that had to move.
     */
    private fun refreshSubscription() {
        subscriptionJob?.cancel()
        subscriptionJob = coroutineScope.launch {
            val user = getUserUseCase().first()
            // No account, a guest, or no store identity to look a purchase up
            // with: there is no plan detail to fetch, only the card to render.
            if (user == null ||
                user.provider.isAnonymous ||
                user.obfuscatedId.isNullOrBlank()
            ) {
                updateLoading(false)
                updateUser(user, null)
                return@launch
            }
            val shouldShowLoading = state.value.currentSubscription == null
            if (shouldShowLoading) updateLoading(true)
            // The RevenueCat entitlement stream never completes, so the
            // loading flag clears on the first emission — code after this
            // collect would never run (that exact bug froze Settings in its
            // skeleton for every non-guest account).
            getActiveSubscriptionUseCase()
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> updateUser(user, result.data)
                        is Result.Error -> updateUser(user, null)
                    }
                    if (shouldShowLoading) updateLoading(false)
                }
        }
    }

    /**
     * Resolves ad entitlement from the backend `subscribed` flag on the local
     * user row, for as long as Settings is open.
     *
     * It used to be resolved from the RevenueCat entitlement stream. That
     * stream is a StateFlow seeded with `null` and the SDK is configured
     * fire-and-forget, so its first emission reports "no subscription" for
     * everyone — which told a subscriber opening Settings that they were
     * eligible for ads and for the rewarded "remove ads" offer they had
     * already paid to be rid of. The backend flag is in the database before
     * the screen composes.
     *
     * The `obfuscatedId` guard survives, but only for a non-subscriber: with
     * no store identity a rewarded grant cannot be attributed, so "unknown"
     * (which blocks ads) is the honest answer rather than "free".
     */
    private fun observeAdsEntitlement() {
        adsEntitlementJob?.cancel()
        adsEntitlementJob = getUserUseCase()
            .distinctUntilChanged()
            .onEach { user ->
                when {
                    user == null -> adsEntitlementCoordinator.markUnknown()
                    user.subscribed ->
                        adsEntitlementCoordinator.markResolved(isSubscribed = true)
                    user.provider.isAnonymous ->
                        adsEntitlementCoordinator.markResolved(isSubscribed = false)
                    user.obfuscatedId.isNullOrBlank() ->
                        adsEntitlementCoordinator.markUnknown()
                    else -> adsEntitlementCoordinator.markResolved(isSubscribed = false)
                }
            }
            .launchIn(coroutineScope)
    }

    private fun observeAdSuppression() {
        adsEntitlementCoordinator.state
            .onEach { entitlementState ->
                val suppressed = entitlementState.isTemporarilySuppressed
                val expiresAt = entitlementState.suppressionExpiresAt
                val remaining = if (suppressed && expiresAt > 0) {
                    ((expiresAt - currentTimeMs()) / 1_000L).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                _state.update {
                    it.copy(
                        isAdsEntitlementResolved = entitlementState.isResolved,
                        isAdSuppressed = suppressed,
                        suppressionRemainingSeconds = remaining,
                    )
                }
                if (suppressed) {
                    startSuppressionCountdown(expiresAt)
                } else {
                    suppressionCountdownJob?.cancel()
                }
            }
            .launchIn(coroutineScope)
    }

    private fun startSuppressionCountdown(expiresAt: Long) {
        suppressionCountdownJob?.cancel()
        suppressionCountdownJob = coroutineScope.launch {
            while (true) {
                // Tick every minute — display unit is hours, sub-minute precision is unnecessary.
                delay(60_000L)
                val remaining = ((expiresAt - currentTimeMs()) / 1_000L)
                    .toInt()
                    .coerceAtLeast(0)
                _state.update { it.copy(suppressionRemainingSeconds = remaining) }
                if (remaining == 0) break
            }
        }
    }

    private fun watchRewardedAd(activity: Any) {
        val currentState = state.value
        if (!currentState.canWatchRewardedAd) {
            if (!currentState.subscribed && !currentState.isAdSuppressed) {
                showErrorSnackbar(stringProvider.get(SharedRes.strings.fetch_user_error))
            }
            return
        }
        if (currentState.isFindingAd) return
        coroutineScope.launch {
            _state.update { it.copy(isFindingAd = true) }
            try {
                // Loaded on demand: the row says it is finding an ad until the
                // chain resolves with a creative or the grace grant.
                removeAdsAdChain.requestRemoveAdsWhenReady(
                    activity = activity,
                    onGranted = { durationMs, grant ->
                        adsEntitlementCoordinator.grantTemporarySuppression(durationMs)
                        announceGrant(grant)
                    },
                    onDeclined = {
                        // User closed the ad before earning the reward — no suppression granted.
                    },
                )
            } finally {
                _state.update { it.copy(isFindingAd = false) }
            }
        }
    }

    /**
     * Says out loud which window the user just got. Without this the grace path
     * is indistinguishable from a no-op: the chain resolves instantly, without
     * presenting an ad, and the only visible effect is the countdown row
     * appearing with a shorter duration than the button promised.
     */
    private fun announceGrant(grant: RemoveAdsGrant) {
        val message = when (grant) {
            RemoveAdsGrant.EARNED -> stringProvider.get(SharedRes.strings.remove_ads_granted)
            RemoveAdsGrant.GRACE -> stringProvider.get(SharedRes.strings.remove_ads_granted_grace)
        }
        coroutineScope.launch { snackbarController.sendEvent(SnackbarEvent(message = message)) }
    }

    private fun currentTimeMs(): Long = Clock.System.now().toEpochMilliseconds()

    private fun showPrivacyOptionsForm(activity: Any) {
        adsSessionCoordinator.showPrivacyOptionsForm(
            activity = activity,
            source = "settings_privacy_options",
        ) { error ->
            if (error != null) {
                showErrorSnackbar(stringProvider.get(SharedRes.strings.ads_consent_error))
            }
        }
    }

    private fun showErrorSnackbar(message: String?) {
        message ?: return
        coroutineScope.launch { snackbarController.sendEvent(SnackbarEvent(message = message)) }
    }

    private fun navigateDeleteAccount() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(DeleteAccount))
        }
    }

    private fun navigateSubscription() {
        coroutineScope.launch {
            _uiEvent.send(
                UiEvent.Navigate(
                    Subscription(
                        plan = state.value.currentPlan,
                        source = Settings,
                    )
                )
            )
        }
    }

    private fun navigateConfirmEmail() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(ConfirmEmail(source = Settings)))
        }
    }

    private fun showUnconfirmedSnackbar() {
        coroutineScope.launch {
            snackbarController.sendEvent(
                SnackbarEvent(
                    message = stringProvider.get(SharedRes.strings.email_not_confirmed),
                    action = SnackbarAction(stringProvider.get(SharedRes.strings.resend)) {
                        navigateConfirmEmail()
                    }
                )
            )
        }
    }

    private fun changeLanguage(language: Language) {
        coroutineScope.launch {
            updateAppLanguage(language)
            monumentSyncDataSource.setState(MonumentSyncState.PENDING)
            monumentsScheduler.startNow()
            monumentsScheduler.schedule()
        }
    }

    private fun openPrivacyPolicy() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(PrivacyPolicy))
        }
    }

    private fun openTerms() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(Terms))
        }
    }

    private fun navigateAbout() {
        coroutineScope.launch {
            _uiEvent.send(UiEvent.Navigate(About))
        }
    }
}
