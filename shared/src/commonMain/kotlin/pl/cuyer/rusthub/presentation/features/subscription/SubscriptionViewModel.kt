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
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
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
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.cancel_current_before_lifetime
import pl.cuyer.rusthub.error_billing_generic
import pl.cuyer.rusthub.error_fetching_subscription_plans
import pl.cuyer.rusthub.no_purchases_to_restore
import pl.cuyer.rusthub.purchase_pending
import pl.cuyer.rusthub.purchases_restored
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.remove_ads_granted
import pl.cuyer.rusthub.remove_ads_granted_grace
import pl.cuyer.rusthub.subscription_already_active
import pl.cuyer.rusthub.subscription_purchase_success
import pl.cuyer.rusthub.subscription_suspended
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
import pl.cuyer.rusthub.presentation.features.settings.isRewardedAdWatchAllowed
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
import kotlin.time.Clock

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
    /**
     * Whether the billing-unavailable rewarded button may run, by the gate the
     * Settings "Remove ads" row uses. False while an ad-free window runs,
     * which [adFreeHoursLeft] then shows instead.
     */
    val canWatchRewardedAd: Boolean = false,
    /** Whole hours left of a running ad-free window; null when none runs. */
    val adFreeHoursLeft: Int? = null,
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
    private var pendingPurchasesJob: Job? = null
    private var errorsJob: Job? = null
    private var connectivityJob: Job? = null

    /** The store sheet and the grant wait after it: one purchase at a time. */
    private var purchaseJob: Job? = null

    init {
        analytics.log(
            AnalyticsEvent.SubscriptionScreenView(source?.toAnalyticsScreenName() ?: "unknown")
        )
        observeLimits()
        observeProStatus()
        observeRewardedAdEligibility()
        refreshSubscription(showLoading = false)
        loadProducts()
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
        // The button is disabled while the gate is closed; checked here too,
        // as Settings does, for a tap that lands before the state catches up.
        if (_state.value.isProcessing || !_state.value.canWatchRewardedAd) return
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

    /**
     * The gate Settings puts on its "Remove ads" row, for this screen's
     * billing-unavailable rewarded button. Without it an ad-free user was
     * offered the window again, and the grace grant that offer can fall
     * through to used to cut a running 24 h window down to 2 h.
     */
    private fun observeRewardedAdEligibility() {
        combine(getUserUseCase(), adsEntitlementCoordinator.state) { user, entitlement ->
            user to entitlement
        }
            .onEach { (user, entitlement) ->
                val suppressed = entitlement.isTemporarilySuppressed
                val remainingMs =
                    entitlement.suppressionExpiresAt - Clock.System.now().toEpochMilliseconds()
                _state.update {
                    it.copy(
                        canWatchRewardedAd = isRewardedAdWatchAllowed(
                            currentUser = user,
                            isAdsEntitlementResolved = entitlement.isResolved,
                            subscribed = user?.subscribed == true,
                            isAdSuppressed = suppressed,
                        ),
                        // A snapshot, not a countdown: the label reads in
                        // whole hours and this screen is short-lived.
                        adFreeHoursLeft = if (suppressed) {
                            (remainingMs / HOUR_MS).toInt().coerceAtLeast(1)
                        } else {
                            null
                        },
                    )
                }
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
        if (purchaseJob?.isActive == true) return
        purchaseJob = coroutineScope.launch {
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
            val purchase = billingRepository
                .launchBillingFlow(activity, id, obfuscated, replaceExisting)
                ?: return@launch
            // The store has taken the payment, and that is the conversion.
            // Counted here, once, by the ViewModel that launched it, before
            // anything below can close the screen: it used to wait for the
            // backend grant, and the wait popped the paywall first.
            analytics.log(
                AnalyticsEvent.SubscriptionPurchaseCompleted(
                    plan,
                    source?.toAnalyticsScreenName() ?: "unknown",
                )
            )
            // RevenueCat purchases carry no server-confirmable token — the
            // store transaction only exposes an order id, and entitlement
            // arrives via the RevenueCat webhook instead of /billing/confirm.
            if (purchase.purchaseToken.isBlank()) {
                awaitWebhookGrant()
            } else {
                confirmPurchase(plan, purchase.purchaseToken)
            }
        }
    }

    /**
     * Legacy path, for a purchase carrying a token the backend verifies itself:
     * confirm it through /billing/confirm, then close the paywall.
     */
    private suspend fun confirmPurchase(plan: SubscriptionPlan, token: String) {
        billingRepository.clearPurchaseCache()
        // Subscriptions confirm by token alone; the one-time product names itself.
        val id = plan.takeIf { it.basePlanId == null }?.productId
        _state.update { it.copy(isProcessing = true) }
        try {
            confirmPurchaseUseCase(token, id)
                .catchAndLog { e ->
                    showErrorSnackbar(e.toUserMessage(stringProvider))
                }
                .collectLatest { result ->
                    when (result) {
                        is Result.Success -> {
                            onPurchaseGranted()
                            refreshUser()
                            _uiEvent.send(UiEvent.NavigateUp)
                        }
                        is Result.Error -> showErrorSnackbar(result.exception.toUserMessage(stringProvider))
                    }
                }
        } finally {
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
     * RevenueCat path. The purchase is already counted; what is left is the
     * entitlement, which reaches the account row by itself - at once through
     * the RevenueCat mirror, or through the webhook, usually 5-60 s later, on
     * a profile refresh. Waits for the row to say subscribed and only then
     * closes the paywall.
     *
     * Nothing navigates during the wait. The refresh used to send NavigateUp
     * on every pass, and the first one popped the paywall, cleared this
     * ViewModel and cancelled the wait before it could count the purchase.
     */
    private suspend fun awaitWebhookGrant() {
        _state.update { it.copy(isProcessing = true) }
        try {
            if (awaitSubscribedAccount()) {
                onPurchaseGranted()
            } else {
                // The store took the payment; the grant is merely late. Say so
                // and close, rather than offer to sell Pro again.
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.purchase_pending)
                    )
                )
            }
            _uiEvent.send(UiEvent.NavigateUp)
        } finally {
            _state.update { it.copy(isProcessing = false) }
        }
    }

    /**
     * Whether the account row says subscribed before [GRANT_WAITS_MS] runs out.
     * Each wait watches the row, so a grant counts the moment it lands however
     * it arrives, and a profile refresh follows each wait that saw none. The
     * first wait comes before any refresh on purpose: `/me` answers
     * `subscribed = false` until the webhook lands, and an early refresh could
     * overwrite the RevenueCat mirror's grant with it.
     */
    private suspend fun awaitSubscribedAccount(): Boolean {
        for (waitMs in GRANT_WAITS_MS) {
            val granted = withTimeoutOrNull(waitMs) {
                getUserUseCase().first { it?.subscribed == true }
            }
            if (granted != null) return true
            refreshUser()
        }
        return getUserUseCase().first()?.subscribed == true
    }

    /**
     * What a granted purchase does besides closing the paywall, on either path.
     * The review ask goes through the coordinator's own scope, so it lands
     * after the paywall has closed and is not lost with this ViewModel.
     */
    private suspend fun onPurchaseGranted() {
        adsEntitlementCoordinator.markResolved(isSubscribed = true)
        reviewPromptCoordinator.noteInteraction(ReviewTrigger.SUBSCRIPTION_PURCHASE_COMPLETED)
        // Restoring and pending purchases both say something; the one that
        // took the money said nothing at all, and the screen just vanished.
        snackbarController.sendEvent(
            SnackbarEvent(
                message = stringProvider.get(SharedRes.strings.subscription_purchase_success)
            )
        )
    }

    /** One profile refresh; the backend's `subscribed` lands on the account row. */
    private suspend fun refreshUser() {
        refreshUserUseCase()
            .catchAndLog { e ->
                showErrorSnackbar(e.toUserMessage(stringProvider))
            }
            .collect()
    }

    private suspend fun showErrorSnackbar(message: String?) {
        message ?: return
        snackbarController.sendEvent(SnackbarEvent(message = message))
    }

    private companion object {
        /**
         * How long each wait for the grant watches the account row before the
         * next profile refresh. About a minute in all: the RevenueCat webhook
         * usually reaches the backend within 5-60 s of the purchase.
         */
        val GRANT_WAITS_MS = longArrayOf(1_500, 2_500, 4_000, 6_000, 8_000, 10_000, 12_000, 15_000)

        const val HOUR_MS = 3_600_000L
    }
}
