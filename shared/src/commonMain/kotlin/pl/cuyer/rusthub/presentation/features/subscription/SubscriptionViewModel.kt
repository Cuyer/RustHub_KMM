package pl.cuyer.rusthub.presentation.features.subscription

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.UNLIMITED
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.BaseViewModel
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.AppLimits
import pl.cuyer.rusthub.domain.model.BillingErrorCode
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.PurchaseReconcileResult
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.model.toMessage
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository
import pl.cuyer.rusthub.domain.usecase.ConfirmPurchaseUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.ReconcilePurchasesUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.presentation.navigation.AppDestination
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.toAnalyticsScreenName
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.RemoveAdsAdChain
import pl.cuyer.rusthub.util.RemoveAdsGrant
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.toUserMessage

/**
 * Which benefit the paywall leads with. The screen is opened from three
 * places that want three different things - the raid cap wants more raids,
 * the raid form's alert toggles want the alerts, everything else wants quiet -
 * and a carousel that always opened on "No ads" answered none of them.
 */
@Immutable
enum class SubscriptionPitch {
    QUIET,
    RAIDS,
    RAID_ALERTS,
}

@Immutable
data class SubscriptionState(
    val products: ImmutableMap<SubscriptionPlan, BillingProduct> = persistentMapOf(),
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val currentPlan: SubscriptionPlan? = null,
    /**
     * The backend's entitlement verdict. [currentPlan] is RevenueCat's plan
     * *detail* and can still be null for a subscriber — the SDK is configured
     * lazily and answers `null` until it has had a round trip — so the screen
     * must not read "no plan" as "not a subscriber".
     */
    val isPro: Boolean = false,
    val hasError: Boolean = false,
    val hasProductsError: Boolean = false,
    val isConnected: Boolean = true,
    /** Server-reported, so the comparison table stops guessing. */
    val limits: AppLimits = AppLimits(),
    /** Set once the store says Pro cannot be bought on this device. */
    val billingUnavailable: Boolean = false,
    val pitch: SubscriptionPitch = SubscriptionPitch.QUIET,
)

sealed interface SubscriptionAction {
    data class Subscribe(val plan: SubscriptionPlan, val activity: Any) : SubscriptionAction
    data object Retry : SubscriptionAction
    data object RestorePurchases : SubscriptionAction
    /** The store cannot sell Pro here; the rewarded window is what remains. */
    data class WatchRewardedAd(val activity: Any) : SubscriptionAction
}

class SubscriptionViewModel(
    private val billingRepository: BillingRepository,
    private val confirmPurchaseUseCase: ConfirmPurchaseUseCase,
    private val reconcilePurchasesUseCase: ReconcilePurchasesUseCase,
    private val refreshUserUseCase: RefreshUserUseCase,
    private val getUserUseCase: GetUserUseCase,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
    private val getProStatusUseCase: GetProStatusUseCase,
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val connectivityObserver: ConnectivityObserver,
    private val analytics: AppAnalytics,
    private val adsEntitlementCoordinator: AdsEntitlementCoordinator,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val removeAdsAdChain: RemoveAdsAdChain,
    initialPlan: SubscriptionPlan? = null,
    private val source: AppDestination? = null,
) : BaseViewModel() {
    private val _uiEvent = Channel<UiEvent>(UNLIMITED)
    val uiEvent = _uiEvent.receiveAsFlow()

    private val _state = MutableStateFlow(
        SubscriptionState(currentPlan = initialPlan, pitch = pitchFor(source))
    )
    val state = _state.stateIn(
        scope = coroutineScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = _state.value
    )

    private var subscriptionJob: Job? = null
    private var productsJob: Job? = null
    private var purchasesJob: Job? = null
    private var pendingPurchasesJob: Job? = null
    private var errorsJob: Job? = null
    private var connectivityJob: Job? = null

    /** Base plans share one product id, so the purchase alone can't name the plan. */
    private var lastLaunchedPlan: SubscriptionPlan? = null

    init {
        analytics.log(
            AnalyticsEvent.SubscriptionScreenView(source?.toAnalyticsScreenName() ?: "unknown")
        )
        observeLimits()
        observeProStatus()
        refreshSubscription(showLoading = false)
        loadProducts()
        observePurchases()
        observePendingPurchases()
        observeErrors()
        observeConnectivity()
        reconcilePurchases()
    }

    fun onAction(action: SubscriptionAction) {
        when (action) {
            is SubscriptionAction.Subscribe -> subscribe(action.plan, action.activity)
            SubscriptionAction.Retry -> retry()
            SubscriptionAction.RestorePurchases -> restorePurchases()
            is SubscriptionAction.WatchRewardedAd -> watchRewardedAd(action.activity)
        }
    }

    private fun pitchFor(source: AppDestination?): SubscriptionPitch = when (source) {
        RaidScheduler -> SubscriptionPitch.RAIDS
        is RaidForm -> SubscriptionPitch.RAID_ALERTS
        else -> SubscriptionPitch.QUIET
    }

    /**
     * The same rewarded trade Settings and the banner offer, for the user the
     * store cannot bill: a dead Subscribe button was the end of every Pro path
     * for them, and this is the one thing the screen can still do for them.
     */
    private fun watchRewardedAd(activity: Any) {
        if (_state.value.isProcessing) return
        coroutineScope.launch {
            // The blocking overlay covers the on-demand load; the chain
            // resolves with a creative or the grace grant either way.
            _state.update { it.copy(isProcessing = true) }
            try {
                removeAdsAdChain.requestRemoveAdsWhenReady(
                    activity = activity,
                    onGranted = { durationMs, grant ->
                        adsEntitlementCoordinator.grantTemporarySuppression(durationMs)
                        val message = when (grant) {
                            RemoveAdsGrant.EARNED -> SharedRes.strings.remove_ads_granted
                            RemoveAdsGrant.GRACE -> SharedRes.strings.remove_ads_granted_grace
                        }
                        coroutineScope.launch {
                            snackbarController.sendEvent(SnackbarEvent(message = stringProvider.get(message)))
                            _uiEvent.send(UiEvent.NavigateUp)
                        }
                    },
                    onDeclined = {},
                )
            } finally {
                _state.update { it.copy(isProcessing = false) }
            }
        }
    }

    private fun retry() {
        refreshSubscription()
        if (_state.value.products.isEmpty() || _state.value.hasProductsError) {
            loadProducts()
        }
    }

    private fun observeLimits() {
        getUserPreferencesUseCase()
            .map { it.limits }
            .distinctUntilChanged()
            .onEach { limits -> _state.update { it.copy(limits = limits) } }
            .launchIn(coroutineScope)
    }

    private fun loadProducts() {
        productsJob?.cancel()
        _state.update { it.copy(isLoading = true, hasProductsError = false) }
        productsJob = billingRepository.queryProducts(
            SubscriptionPlan.entries.mapNotNull { plan ->
                plan.basePlanId ?: plan.name.let { null }
            } + SubscriptionPlan.LIFETIME.productId
        )
            .onEach { list ->
                val map = list.associateBy { it.id }
                _state.update { item ->
                    item.copy(
                        products = SubscriptionPlan.entries
                            .mapNotNull { plan ->
                                val product = if (plan.basePlanId != null) {
                                    map[plan.basePlanId]
                                } else {
                                    map[plan.productId]
                                }
                                product?.let { plan to it }
                            }
                            .toMap()
                            .toImmutableMap(),
                        isLoading = false,
                        hasProductsError = false
                    )
                }
            }
            .catch { e ->
                if (e is CancellationException) throw e
                _state.update { it.copy(isLoading = false, hasProductsError = true) }
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(
                            SharedRes.strings.error_fetching_subscription_plans
                        ),
                        action = SnackbarAction(
                            stringProvider.get(SharedRes.strings.refresh)
                        ) {
                            loadProducts()
                        }
                    )
                )
            }
            .launchIn(coroutineScope)
    }

    private fun observePurchases() {
        purchasesJob?.cancel()

        purchasesJob = billingRepository
            .purchaseFlow
            .distinctUntilChanged()
            .onEach { purchase ->
                confirmPurchase(purchase.productId, purchase.purchaseToken)
            }
            .launchIn(coroutineScope)
    }

    private fun observePendingPurchases() {
        pendingPurchasesJob?.cancel()

        pendingPurchasesJob = billingRepository
            .pendingPurchaseFlow
            .onEach {
                _state.update { s -> s.copy(isProcessing = false) }
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.purchase_pending)
                    )
                )
            }
            .launchIn(coroutineScope)
    }

    // Replays purchases the backend may have missed (pending payments that
    // settled while the app was closed, confirm calls lost to process death).
    private fun reconcilePurchases() {
        coroutineScope.launch {
            val result = runCatching { reconcilePurchasesUseCase() }
                .onFailure { CrashReporter.recordException(it) }
                .getOrDefault(PurchaseReconcileResult.NOTHING)
            if (result == PurchaseReconcileResult.CONFIRMED) {
                refreshSubscription(showLoading = false)
            }
        }
    }

    // Manual restore: re-confirms every owned purchase (force), so users can
    // recover entitlement after reinstall, account switch, or stale server
    // state without support intervention.
    //
    // The message reports what changed for the user, not what the pipeline
    // did: a forced pass re-confirms purchases the account already had, so
    // "restored" is only truthful when access was actually missing before.
    private fun restorePurchases() {
        if (_state.value.isProcessing) return
        coroutineScope.launch {
            _state.update { it.copy(isProcessing = true) }
            val hadPlan = _state.value.currentPlan != null
            runCatching { reconcilePurchasesUseCase(force = true) }
                .onSuccess { result ->
                    val message = when (result) {
                        PurchaseReconcileResult.SUSPENDED_FOUND ->
                            SharedRes.strings.subscription_suspended

                        PurchaseReconcileResult.PENDING_FOUND ->
                            SharedRes.strings.purchase_pending

                        // Re-sync either way: the backend may have moved on its
                        // own (RTDN, or the RevenueCat webhook a restore just
                        // triggered — that grant lands a moment after the sync
                        // returns, so poll briefly before declaring nothing).
                        PurchaseReconcileResult.CONFIRMED,
                        PurchaseReconcileResult.NOTHING -> {
                            var plan = reloadSubscription()
                            repeat(6) {
                                if (plan != null) return@repeat
                                delay(700)
                                runCatching { refreshUser() }
                                plan = reloadSubscription()
                            }
                            when {
                                plan == null -> SharedRes.strings.no_purchases_to_restore
                                hadPlan -> SharedRes.strings.subscription_already_active
                                else -> SharedRes.strings.purchases_restored
                            }
                        }
                    }
                    snackbarController.sendEvent(
                        SnackbarEvent(message = stringProvider.get(message))
                    )
                }
                .onFailure { e ->
                    CrashReporter.recordException(e)
                    showErrorSnackbar(
                        e.toUserMessage(stringProvider)
                            ?: stringProvider.get(SharedRes.strings.error_billing_generic)
                    )
                }
            _state.update { it.copy(isProcessing = false) }
        }
    }

    /** Single-shot entitlement refresh; returns the plan now in state. */
    private suspend fun reloadSubscription(): SubscriptionPlan? {
        subscriptionJob?.cancel()
        applySubscriptionResult(getActiveSubscriptionUseCase().first())
        return _state.value.currentPlan
    }

    /**
     * Applies RevenueCat's answer as plan detail only. Ad suppression and the
     * PRO verdict come from [observeProStatus]; RevenueCat reporting no plan
     * is routinely just "the SDK has not answered yet", and treating that as
     * "not subscribed" is what let a paying user be offered ads on this very
     * screen.
     */
    private fun applySubscriptionResult(result: Result<ActiveSubscription?>) {
        when (result) {
            is Result.Success ->
                _state.update { it.copy(currentPlan = result.data?.plan, hasError = false) }

            is Result.Error ->
                _state.update { it.copy(currentPlan = null, hasError = true) }
        }
    }

    /**
     * The backend flag drives both the screen's PRO state and ad suppression.
     * An unresolved verdict ([ProStatus.UNKNOWN] — no user row) leaves ad
     * entitlement unknown, which blocks ads rather than guessing.
     */
    private fun observeProStatus() {
        getProStatusUseCase()
            .onEach { status ->
                when (status) {
                    ProStatus.UNKNOWN -> adsEntitlementCoordinator.markUnknown()
                    else -> adsEntitlementCoordinator.markResolved(
                        isSubscribed = status == ProStatus.PRO,
                    )
                }
                _state.update { it.copy(isPro = status == ProStatus.PRO) }
            }
            .launchIn(coroutineScope)
    }

    private fun observeErrors() {
        errorsJob?.cancel()

        // Deliberately no distinctUntilChanged: cancelling the sheet twice in
        // a row should surface feedback both times.
        errorsJob = billingRepository
            .errorFlow
            .onEach { code ->
                if (code == BillingErrorCode.BILLING_UNAVAILABLE) {
                    _state.update { it.copy(billingUnavailable = true) }
                }
                showErrorSnackbar(code.toMessage(stringProvider))
            }
            .launchIn(coroutineScope)
    }

    private fun observeConnectivity() {
        connectivityJob?.cancel()

        connectivityJob = connectivityObserver.isConnected
            .onEach { connected ->
                val wasDisconnected = state.value.isConnected.not() && connected
                _state.update { it.copy(isConnected = connected) }
                if (wasDisconnected) {
                    refreshSubscription()
                    if (_state.value.products.isEmpty()) {
                        loadProducts()
                    }
                }
            }
            .launchIn(coroutineScope)
    }

    private fun subscribe(plan: SubscriptionPlan, activity: Any) {
        coroutineScope.launch {
            if (plan == SubscriptionPlan.LIFETIME && _state.value.currentPlan in listOf(SubscriptionPlan.MONTHLY, SubscriptionPlan.YEARLY)) {
                snackbarController.sendEvent(
                    SnackbarEvent(stringProvider.get(SharedRes.strings.cancel_current_before_lifetime))
                )
                return@launch
            }
            val current = _state.value.currentPlan
            val replaceExisting =
                current != null && current != plan && current.productId == plan.productId
            val id = plan.basePlanId ?: plan.productId
            val obfuscated = getUserUseCase().first()?.obfuscatedId
            analytics.log(
                AnalyticsEvent.SubscriptionPurchaseStarted(
                    plan,
                    source?.toAnalyticsScreenName() ?: "unknown",
                )
            )
            lastLaunchedPlan = plan
            billingRepository.launchBillingFlow(activity, id, obfuscated, replaceExisting)
        }
    }

    private fun confirmPurchase(productId: String, token: String) {
        // RevenueCat purchases carry no server-confirmable token — the store
        // transaction only exposes an order id, and entitlement arrives via
        // the RevenueCat webhook instead of /billing/confirm. Wait for that
        // grant to land on the account rather than replaying the legacy call.
        if (token.isBlank()) {
            awaitWebhookGrant(productId)
            return
        }
        coroutineScope.launch {
            billingRepository.clearPurchaseCache()
            // Subscription purchases report the shared product id, never the
            // base plan, so prefer the plan this session actually launched.
            val plan = lastLaunchedPlan?.takeIf { it.productId == productId }
                ?: SubscriptionPlan.entries.firstOrNull { it.basePlanId == productId || it.productId == productId }
            val id = plan?.takeIf { it.basePlanId == null }?.productId
            _state.update { it.copy(isProcessing = true) }
            confirmPurchaseUseCase(token, id)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            adsEntitlementCoordinator.markResolved(isSubscribed = true)
                            plan?.let {
                                analytics.log(
                                    AnalyticsEvent.SubscriptionPurchaseCompleted(
                                        it,
                                        source?.toAnalyticsScreenName() ?: "unknown",
                                    )
                                )
                            }
                            reviewPromptCoordinator.onPositiveInteraction(
                                ReviewTrigger.SUBSCRIPTION_PURCHASE_COMPLETED
                            )
                            // `refreshUser` pops the paywall, so without this a
                            // completed purchase just made the screen vanish.
                            // Restoring and pending purchases both say
                            // something; the one that took the money said
                            // nothing at all.
                            snackbarController.sendEvent(
                                SnackbarEvent(
                                    message = stringProvider.get(
                                        SharedRes.strings.subscription_purchase_success
                                    )
                                )
                            )
                            refreshUser()
                        }
                        is Result.Error -> showErrorSnackbar(result.exception.toUserMessage(stringProvider))
                    }
                }
            _state.update { it.copy(isProcessing = false) }
        }
    }

    private fun refreshSubscription(showLoading: Boolean = true) {
        subscriptionJob?.cancel()
        subscriptionJob = coroutineScope.launch {
            if (showLoading) {
                _state.update { it.copy(isLoading = true, hasError = false) }
            } else {
                _state.update { it.copy(hasError = false) }
            }
            // The RevenueCat entitlement stream never completes; clear the
            // loading flag on the first emission instead of after collection.
            getActiveSubscriptionUseCase()
                .collectLatest { result ->
                    applySubscriptionResult(result)
                    _state.update { it.copy(isLoading = false) }
                }
        }
    }

    /**
     * RevenueCat path: the webhook usually grants within a second or two of
     * the purchase; poll the profile until `subscribed` flips, then run the
     * same success side-effects as a confirmed legacy purchase.
     */
    private fun awaitWebhookGrant(productId: String) {
        coroutineScope.launch {
            _state.update { it.copy(isProcessing = true) }
            val plan = lastLaunchedPlan?.takeIf { it.productId == productId }
                ?: SubscriptionPlan.entries.firstOrNull {
                    it.basePlanId == productId || it.productId == productId
                }
            var subscribed = false
            repeat(10) {
                runCatching { refreshUser() }
                subscribed = getUserUseCase().first()?.subscribed == true
                if (subscribed) return@repeat
                delay(700)
            }
            if (subscribed) {
                adsEntitlementCoordinator.markResolved(isSubscribed = true)
                plan?.let {
                    analytics.log(
                        AnalyticsEvent.SubscriptionPurchaseCompleted(
                            it,
                            source?.toAnalyticsScreenName() ?: "unknown",
                        )
                    )
                }
                reviewPromptCoordinator.onPositiveInteraction(
                    ReviewTrigger.SUBSCRIPTION_PURCHASE_COMPLETED
                )
                refreshSubscription(showLoading = false)
            } else {
                // The store completed the purchase; the grant is merely late.
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.purchase_pending)
                    )
                )
            }
            _state.update { it.copy(isProcessing = false) }
        }
    }

    private suspend fun refreshUser() {
        refreshUserUseCase()
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collectLatest { _uiEvent.send(UiEvent.NavigateUp) }
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(SnackbarEvent(message = message))
    }
}
