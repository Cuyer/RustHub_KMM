package pl.cuyer.rusthub.data.billing

import android.app.Activity
import android.content.Context
import android.os.Build
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.InAppMessageParams
import com.android.billingclient.api.InAppMessageResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryProductDetailsResult
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import pl.cuyer.rusthub.domain.model.BillingErrorCode
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.domain.model.PurchaseInfo
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.util.CrashReporter
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

class BillingRepositoryImpl(context: Context) : BillingRepository {
    private val _purchaseFlow = MutableSharedFlow<PurchaseInfo>(extraBufferCapacity = 1)
    override val purchaseFlow = _purchaseFlow.asSharedFlow()
    private val _pendingPurchaseFlow = MutableSharedFlow<PurchaseInfo>(extraBufferCapacity = 1)
    override val pendingPurchaseFlow = _pendingPurchaseFlow.asSharedFlow()
    private val _errorFlow = MutableSharedFlow<BillingErrorCode>(extraBufferCapacity = 1)
    override val errorFlow = _errorFlow.asSharedFlow()

    private val connected = MutableStateFlow(false)

    private data class ProductData(val details: ProductDetails, val offerToken: String?)

    private val productMap = mutableMapOf<String, ProductData>()

    private val billingClient = BillingClient.newBuilder(context)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .setListener { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases?.forEach {
                    handlePurchase(it)
                }
            } else {
                logFlowFailure(billingResult)
                _errorFlow.tryEmit(billingResult.toDetailedErrorCode())
            }
        }
        .enableAutoServiceReconnection()
        .build()

    init {
        // Setup must complete before any other call; auto reconnection only
        // re-establishes a connection that was lost, not the first one.
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                val ok = billingResult.responseCode == BillingClient.BillingResponseCode.OK
                connected.value = ok
                if (!ok) {
                    CrashReporter.log(
                        "Billing setup failed: code=${billingResult.responseCode} ${billingResult.debugMessage}"
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                // Auto service reconnection restores the session on the next call.
                connected.value = false
            }
        })
    }

    // Best effort: cold-start callers would otherwise race the initial setup.
    // After the timeout the request proceeds anyway and surfaces the store's
    // own SERVICE_DISCONNECTED if the connection is genuinely down.
    private suspend fun awaitConnection() {
        withTimeoutOrNull(CONNECTION_TIMEOUT_MS) { connected.first { it } }
    }

    // The ktx suspend wrapper drops the unfetched-product list, so bridge the
    // callback API instead: unfetched entries name exactly why a plan is
    // missing from the paywall (PRODUCT_NOT_FOUND, NO_ELIGIBLE_OFFER, ...).
    private suspend fun queryProductDetailsFull(
        params: QueryProductDetailsParams,
    ): Pair<BillingResult, QueryProductDetailsResult> =
        suspendCancellableCoroutine { continuation ->
            billingClient.queryProductDetailsAsync(params) { billingResult, result ->
                continuation.resume(billingResult to result)
            }
        }

    private fun logUnfetched(result: QueryProductDetailsResult) {
        val unfetched = result.unfetchedProductList
        if (unfetched.isNotEmpty()) {
            CrashReporter.log(
                "Billing products unfetched: " +
                    unfetched.joinToString { "${it.productId}(status=${it.statusCode})" }
            )
        }
    }

    override fun queryProducts(ids: List<String>): Flow<List<BillingProduct>> = callbackFlow {
        val subsPlans = SubscriptionPlan.entries.filter { it.basePlanId != null && ids.contains(it.basePlanId) }
        val inappPlans = SubscriptionPlan.entries.filter { it.basePlanId == null && ids.contains(it.productId) }

        awaitConnection()
        val result = mutableListOf<BillingProduct>()

        if (subsPlans.isNotEmpty()) {
            val subsProducts = listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(SubscriptionPlan.SUBSCRIPTION_ID)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            )

            val subsParams = QueryProductDetailsParams.newBuilder().setProductList(subsProducts).build()

            val (subsBilling, subsResult) = withContext(Dispatchers.IO) {
                queryProductDetailsFull(subsParams)
            }

            val subsList = mutableListOf<BillingProduct>()
            if (subsBilling.responseCode == BillingClient.BillingResponseCode.OK) {
                logUnfetched(subsResult)
                subsResult.productDetailsList.forEach { pd ->
                    pd.subscriptionOfferDetails
                        ?.groupBy { it.basePlanId }
                        ?.forEach { (planId, offers) ->
                            if (subsPlans.any { it.basePlanId == planId }) {
                                val offer = offers.selectBestOffer() ?: return@forEach
                                productMap[planId] = ProductData(pd, offer.offerToken)
                                subsList.add(pd.toBillingProduct(planId, offer))
                            }
                        }
                }
            } else {
                _errorFlow.tryEmit(subsBilling.responseCode.toErrorCode())
            }
            result.addAll(subsList)
        }

        if (inappPlans.isNotEmpty()) {
            val inappProducts = inappPlans.map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it.productId)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }
            val inappParams = QueryProductDetailsParams.newBuilder().setProductList(inappProducts).build()

            val (inappBilling, inappResult) = withContext(Dispatchers.IO) {
                queryProductDetailsFull(inappParams)
            }

            val inappList = mutableListOf<BillingProduct>()
            if (inappBilling.responseCode == BillingClient.BillingResponseCode.OK) {
                logUnfetched(inappResult)
                inappResult.productDetailsList.forEach { pd ->
                    val id = pd.productId
                    if (inappPlans.any { it.productId == id }) {
                        productMap[id] = ProductData(pd, null)
                        inappList.add(pd.toBillingProduct(id))
                    }
                }
            } else {
                _errorFlow.tryEmit(inappBilling.responseCode.toErrorCode())
            }
            result.addAll(inappList)
        }

        trySend(result)
        close()
        awaitClose {}
    }

    override suspend fun getOwnedPurchases(): List<PurchaseInfo> = withContext(Dispatchers.IO) {
        awaitConnection()
        val subsParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            // Suspended subscriptions are excluded by default; include them so
            // reconciliation can tell the user to fix the payment instead of
            // silently seeing nothing.
            .includeSuspendedSubscriptions(true)
            .build()
        val inappParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        (queryOwned(subsParams, BillingClient.ProductType.SUBS) +
            queryOwned(inappParams, BillingClient.ProductType.INAPP))
            .mapNotNull { it.toPurchaseInfo() }
    }

    private suspend fun queryOwned(params: QueryPurchasesParams, label: String): List<Purchase> {
        val result = billingClient.queryPurchasesAsync(params)
        return if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            result.purchasesList
        } else {
            // Reconciliation is a background concern; log instead of pushing a
            // snackbar through errorFlow.
            CrashReporter.log(
                "Billing owned-purchases query failed for $label: " +
                    "code=${result.billingResult.responseCode}"
            )
            emptyList()
        }
    }

    override suspend fun showSubscriptionStatusMessages(activity: Any): String? {
        val act = activity as? Activity ?: return null
        awaitConnection()
        if (!billingClient.isReady) return null
        val params = InAppMessageParams.newBuilder()
            .addInAppMessageCategoryToShow(InAppMessageParams.InAppMessageCategoryId.TRANSACTIONAL)
            .build()
        return suspendCancellableCoroutine { continuation ->
            val resumed = AtomicBoolean(false)
            fun finish(token: String?) {
                if (resumed.compareAndSet(false, true) && continuation.isActive) {
                    continuation.resume(token)
                }
            }
            val launched = runCatching {
                billingClient.showInAppMessages(act, params) { result ->
                    val token = result.purchaseToken
                        ?.takeIf {
                            result.responseCode ==
                                InAppMessageResult.InAppMessageResponseCode.SUBSCRIPTION_STATUS_UPDATED
                        }
                        ?.takeIf { it.isNotBlank() }
                    finish(token)
                }
            }.getOrNull()
            if (launched == null || launched.responseCode != BillingClient.BillingResponseCode.OK) {
                finish(null)
            }
        }
    }

    override suspend fun launchBillingFlow(
        activity: Any,
        productId: String,
        obfuscatedId: String?,
        replaceExisting: Boolean,
    ) {
        val act = activity as? Activity ?: return
        if (act.isFinishing || act.isDestroyed) {
            CrashReporter.log("Billing launch skipped: activity is not in a valid state.")
            _errorFlow.tryEmit(BillingErrorCode.SERVICE_UNAVAILABLE)
            return
        }
        if (!isPlayStoreAvailable(act)) {
            CrashReporter.log("Billing launch skipped: Play Store unavailable.")
            _errorFlow.tryEmit(BillingErrorCode.BILLING_UNAVAILABLE)
            return
        }
        val data = productMap[productId] ?: run {
            _errorFlow.tryEmit(BillingErrorCode.ITEM_UNAVAILABLE)
            return
        }
        awaitConnection()
        if (!billingClient.isReady) {
            _errorFlow.tryEmit(BillingErrorCode.SERVICE_DISCONNECTED)
            return
        }
        if (data.details.productType == BillingClient.ProductType.SUBS) {
            val subscriptionsFeature = billingClient
                .isFeatureSupported(BillingClient.FeatureType.SUBSCRIPTIONS)
            if (subscriptionsFeature.responseCode != BillingClient.BillingResponseCode.OK) {
                CrashReporter.log(
                    "Billing launch skipped: subscriptions not supported (code=${subscriptionsFeature.responseCode})."
                )
                _errorFlow.tryEmit(BillingErrorCode.FEATURE_NOT_SUPPORTED)
                return
            }
        }
        val oldPurchaseToken = if (replaceExisting && data.details.productType == BillingClient.ProductType.SUBS) {
            findOwnedSubscriptionToken(data.details.productId)
        } else {
            null
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(data.details)
        if (data.details.productType == BillingClient.ProductType.SUBS) {
            val token = data.offerToken ?: run {
                _errorFlow.tryEmit(BillingErrorCode.DEVELOPER_ERROR)
                return
            }
            productParams.setOfferToken(token)
            if (oldPurchaseToken != null) {
                productParams.setSubscriptionProductReplacementParams(
                    BillingFlowParams.ProductDetailsParams.SubscriptionProductReplacementParams
                        .newBuilder()
                        .setOldProductId(data.details.productId)
                        // Immediate switch; the unused remainder of the old
                        // period is converted into time on the new plan.
                        .setReplacementMode(
                            BillingFlowParams.ProductDetailsParams
                                .SubscriptionProductReplacementParams.ReplacementMode
                                .WITH_TIME_PRORATION
                        )
                        .build()
                )
            }
        }
        val paramsBuilder = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams.build()))
        if (oldPurchaseToken != null) {
            paramsBuilder.setSubscriptionUpdateParams(
                BillingFlowParams.SubscriptionUpdateParams.newBuilder()
                    .setOldPurchaseToken(oldPurchaseToken)
                    .build()
            )
        }
        obfuscatedId?.let { paramsBuilder.setObfuscatedAccountId(it) }
        val result = runCatching {
            billingClient.launchBillingFlow(act, paramsBuilder.build())
        }.onFailure { throwable ->
            CrashReporter.log(
                "Billing launch failed before UI (productId=$productId, type=${data.details.productType}, fingerprint=${Build.FINGERPRINT})."
            )
            CrashReporter.recordException(throwable)
            _errorFlow.tryEmit(BillingErrorCode.BILLING_UNAVAILABLE)
        }.getOrNull() ?: return
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            logFlowFailure(result)
            _errorFlow.tryEmit(result.responseCode.toErrorCode())
        }
    }

    override fun clearPurchaseCache() {
        // Purchase events are one-shot, so there is no replay cache to clear.
    }

    private suspend fun findOwnedSubscriptionToken(productId: String): String? {
        val result = withContext(Dispatchers.IO) {
            billingClient.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder()
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            )
        }
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            CrashReporter.log(
                "Billing plan-change lookup failed: code=${result.billingResult.responseCode}"
            )
            return null
        }
        return result.purchasesList.firstOrNull { purchase ->
            purchase.products.contains(productId) &&
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED
        }?.purchaseToken
    }

    private fun logFlowFailure(billingResult: BillingResult) {
        CrashReporter.log(
            "Billing flow failed: code=${billingResult.responseCode} " +
                "subCode=${billingResult.onPurchasesUpdatedSubResponseCode} " +
                billingResult.debugMessage
        )
    }

    // The 8.0 sub-response codes name the actual reason a flow failed; prefer
    // them over the coarse top-level code when present.
    private fun BillingResult.toDetailedErrorCode(): BillingErrorCode =
        when (onPurchasesUpdatedSubResponseCode) {
            BillingClient.OnPurchasesUpdatedSubResponseCode
                .PAYMENT_DECLINED_DUE_TO_INSUFFICIENT_FUNDS -> BillingErrorCode.PAYMENT_DECLINED

            BillingClient.OnPurchasesUpdatedSubResponseCode
                .USER_INELIGIBLE -> BillingErrorCode.OFFER_NOT_ELIGIBLE

            else -> responseCode.toErrorCode()
        }

    private fun Purchase.toPurchaseInfo(): PurchaseInfo? {
        val product = products.firstOrNull() ?: return null
        return PurchaseInfo(
            productId = product,
            purchaseToken = purchaseToken,
            pending = purchaseState == Purchase.PurchaseState.PENDING,
            acknowledged = isAcknowledged,
            suspended = isSuspended,
        )
    }

    private fun handlePurchase(purchase: Purchase) {
        val info = purchase.toPurchaseInfo() ?: return
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> _purchaseFlow.tryEmit(info)
            Purchase.PurchaseState.PENDING -> _pendingPurchaseFlow.tryEmit(info)
            else -> Unit
        }
    }

    private fun ProductDetails.toBillingProduct(
        planId: String,
        offer: ProductDetails.SubscriptionOfferDetails
    ): BillingProduct {
        val phases = offer.pricingPhases.pricingPhaseList
        val paidPhase = phases.firstOrNull { it.priceAmountMicros > 0L }
        val price = paidPhase?.formattedPrice ?: phases.firstOrNull()?.formattedPrice ?: ""
        val hasFreeTrial = phases.any { it.isFreeTrialPhase() }
        return BillingProduct(
            id = planId,
            title = name,
            description = description,
            price = price,
            hasFreeTrial = hasFreeTrial
        )
    }

    private fun ProductDetails.toBillingProduct(productId: String): BillingProduct {
        val price = oneTimePurchaseOfferDetails?.formattedPrice ?: ""
        return BillingProduct(id = productId, title = name, description = description, price = price)
    }

    private companion object {
        const val CONNECTION_TIMEOUT_MS = 5_000L
    }
}

private fun isPlayStoreAvailable(context: Context): Boolean {
    return runCatching {
        val appInfo = context.packageManager.getApplicationInfo("com.android.vending", 0)
        appInfo.enabled
    }.getOrDefault(false)
}

private fun Int.toErrorCode(): BillingErrorCode {
    return when (this) {
        BillingClient.BillingResponseCode.USER_CANCELED -> BillingErrorCode.USER_CANCELED
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE -> BillingErrorCode.SERVICE_UNAVAILABLE
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> BillingErrorCode.BILLING_UNAVAILABLE
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> BillingErrorCode.ITEM_UNAVAILABLE
        BillingClient.BillingResponseCode.DEVELOPER_ERROR -> BillingErrorCode.DEVELOPER_ERROR
        BillingClient.BillingResponseCode.ERROR -> BillingErrorCode.ERROR
        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> BillingErrorCode.ITEM_ALREADY_OWNED
        BillingClient.BillingResponseCode.ITEM_NOT_OWNED -> BillingErrorCode.ITEM_NOT_OWNED
        BillingClient.BillingResponseCode.NETWORK_ERROR -> BillingErrorCode.NETWORK_ERROR
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> BillingErrorCode.SERVICE_DISCONNECTED
        BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED -> BillingErrorCode.FEATURE_NOT_SUPPORTED
        else -> BillingErrorCode.UNKNOWN
    }
}

private fun List<ProductDetails.SubscriptionOfferDetails>.selectBestOffer(): ProductDetails.SubscriptionOfferDetails? {
    return sortedWith(compareByDescending { it.hasFreeTrial() }).firstOrNull()
}

private fun ProductDetails.SubscriptionOfferDetails.hasFreeTrial(): Boolean {
    return pricingPhases.pricingPhaseList.any { it.isFreeTrialPhase() }
}

private fun ProductDetails.PricingPhase.isFreeTrialPhase(): Boolean {
    return priceAmountMicros == 0L && billingPeriod.isNotBlank()
}
