package pl.cuyer.rusthub.presentation.features.startup

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.MonumentSyncState
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.UserPreferences
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.domain.model.isAnonymous
import pl.cuyer.rusthub.domain.model.isPasswordBased
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseSyncDataSource
import pl.cuyer.rusthub.domain.usecase.CheckEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.EnsureMessagingRegistrationUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshAppLimitsUseCase
import pl.cuyer.rusthub.domain.usecase.SetEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.SetSubscribedUseCase
import pl.cuyer.rusthub.domain.usecase.SyncForceWipeTopicsUseCase
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.MonumentsScheduler
import pl.cuyer.rusthub.util.PurchaseSyncScheduler
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.getCurrentAppLanguage

class StartupViewModel(
    private val snackbarController: SnackbarController,
    private val getUserUseCase: GetUserUseCase,
    private val checkEmailConfirmedUseCase: CheckEmailConfirmedUseCase,
    private val setEmailConfirmedUseCase: SetEmailConfirmedUseCase,
    private val setSubscribedUseCase: SetSubscribedUseCase,
    private val stringProvider: StringProvider,
    getUserPreferencesUseCase: GetUserPreferencesUseCase,
    private val monumentsScheduler: MonumentsScheduler,
    private val monumentDataSource: MonumentDataSource,
    private val monumentSyncDataSource: MonumentSyncDataSource,
    private val purchaseSyncDataSource: PurchaseSyncDataSource,
    private val purchaseSyncScheduler: PurchaseSyncScheduler,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val ensureMessagingRegistrationUseCase: EnsureMessagingRegistrationUseCase,
    private val syncForceWipeTopicsUseCase: SyncForceWipeTopicsUseCase,
    private val refreshAppLimitsUseCase: RefreshAppLimitsUseCase,
) : BaseViewModel() {

    private val initializationJob = coroutineScope.launch(start = CoroutineStart.LAZY) {
        initialize()
    }
    private val preferencesFlow = getUserPreferencesUseCase()
        .stateIn(
            scope = coroutineScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    private val _state = MutableStateFlow(StartupState())
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var preferencesJob: Job? = null
    private var startupJob: Job? = null

    init {
        observePreferences()
        observeMonumentsScheduling()
        startupJob?.cancel()
        startupJob = coroutineScope.launch {
            withContext(Dispatchers.Default) {
                if (purchaseSyncDataSource.getPendingOperations().isNotEmpty()) {
                    purchaseSyncScheduler.schedule()
                }
            }
            initializationJob.start()
        }
        // The startup reconcile is gone. It was written for Play Billing,
        // where it replayed purchases the backend may have missed; under
        // RevenueCat `getOwnedPurchases()` answers empty by construction, so
        // it could never confirm anything. Its one remaining effect —
        // `syncPurchases`, pushing store-owned purchases into RevenueCat — is
        // what the SDK already does for itself on configure and on every
        // foreground (`autoSyncPurchases`, on by default). Keeping the call
        // here only bought a Play Billing connection plus a network round trip
        // on the splash-gated path of every cold start, for every user
        // including guests. The paywall (SubscriptionViewModel.init) and the
        // explicit "Restore purchases" action still reconcile for real.
    }

    private fun observeMonumentsScheduling() {
        getUserUseCase()
            .map { it != null }
            .distinctUntilChanged()
            .onEach { hasUser ->
                if (hasUser) {
                    withContext(Dispatchers.Default) {
                        if (monumentDataSource.isEmpty(getCurrentAppLanguage())) {
                            monumentSyncDataSource.setState(MonumentSyncState.PENDING)
                            monumentsScheduler.startNow()
                        } else {
                            monumentsScheduler.schedule()
                        }
                    }
                }
            }
            .catchAndLog { }
            .launchIn(coroutineScope)
    }

    private fun observePreferences() {
        preferencesJob?.cancel()

        preferencesJob = preferencesFlow
            .onEach { prefs ->
                val theme = if (prefs.useSystemColors) Theme.SYSTEM else prefs.themeConfig
                updateTheme(theme, prefs.useDynamicColor)
            }
            .catchAndLog { e ->
                Napier.e("Error reading preferences", e)
            }
            .launchIn(coroutineScope)
    }

    private suspend fun initialize() {
        updateLoadingState(true)
        try {
            val user = getUserUseCase().first()
            startMessagingRegistrationRecovery(user)
            refreshAdsEntitlement(user)
            if (user != null && user.provider.isPasswordBased) {
                when (val result = checkEmailConfirmedUseCase().first()) {
                    is Result.Success -> {
                        setEmailConfirmedUseCase(result.data.emailConfirmed)
                        setSubscribedUseCase(result.data.subscribed)
                    }
                    is Result.Error -> Unit
                }
            }
            updateStartDestination(user)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            showErrorSnackbar(stringProvider.get(SharedRes.strings.fetch_user_error))
            updateStartDestination(null)
        } finally {
            updateLoadingState(false)
        }
    }

    private fun startMessagingRegistrationRecovery(user: User?) {
        coroutineScope.launch(Dispatchers.Default) {
            try {
                recoverMessagingRegistrationAfterStartup(user) {
                    ensureMessagingRegistrationUseCase()
                }
                // Topic membership lives on the FCM installation, not with the
                // local opt-in, so the two can drift apart after a data clear
                // or a restore. Re-asserting here is cheap; Firebase dedupes.
                syncForceWipeTopicsUseCase()
                // Keeps the paywall's free-plan numbers in step with the
                // deployment instead of whatever was compiled in.
                refreshAppLimitsUseCase()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                CrashReporter.recordException(e)
            }
        }
    }

    private suspend fun refreshAdsEntitlement(user: User?) {
        when {
            user == null || user.provider.isAnonymous -> {
                adsEntitlementCoordinator.markResolved(isSubscribed = false)
            }

            user.obfuscatedId == null -> {
                adsEntitlementCoordinator.markUnknown()
            }

            else -> {
                when (val result = getActiveSubscriptionUseCase().first()) {
                    is Result.Success -> {
                        adsEntitlementCoordinator.markResolved(
                            isSubscribed = result.data.grantsAdFreeAccess()
                        )
                    }

                    is Result.Error -> {
                        adsEntitlementCoordinator.markUnknown()
                    }
                }
            }
        }
    }

    private fun updateLoadingState(loading: Boolean) {
        _state.update { it.copy(isLoading = loading) }
    }

    private fun updateStartDestination(user: User?) {
        _state.update {
            it.copy(
                startDestination = if (user == null) Onboarding else ServerList
            )
        }
    }

    private fun updateTheme(theme: Theme, dynamicColor: Boolean) {
        _state.update {
            it.copy(theme = theme, dynamicColors = dynamicColor)
        }
    }

    private fun showErrorSnackbar(message: String?) {
        message ?: return
        coroutineScope.launch {
            snackbarController.sendEvent(SnackbarEvent(message = message))
        }
    }
}

internal suspend fun recoverMessagingRegistrationAfterStartup(
    user: User?,
    ensureRegistered: suspend () -> Boolean,
): Boolean {
    if (user == null) return false
    return ensureRegistered()
}
