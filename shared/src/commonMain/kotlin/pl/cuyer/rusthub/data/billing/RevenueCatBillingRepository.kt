package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.ktx.awaitCustomerInfo
import com.revenuecat.purchases.kmp.ktx.awaitOfferings
import com.revenuecat.purchases.kmp.ktx.awaitPurchase
import com.revenuecat.purchases.kmp.ktx.awaitSyncPurchases
import com.revenuecat.purchases.kmp.models.Package
import com.revenuecat.purchases.kmp.models.PurchasesErrorCode
import com.revenuecat.purchases.kmp.models.PurchasesException
import com.revenuecat.purchases.kmp.models.PurchasesTransactionException
import com.revenuecat.purchases.kmp.models.freePhase
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import pl.cuyer.rusthub.domain.model.BillingErrorCode
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.domain.model.PurchaseInfo
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository

/**
 * RevenueCat-backed [BillingRepository] (W3) — one entitlement source of truth
 * for both platforms, replacing Play Billing on Android and the empty stub on
 * iOS. Skeleton: compiles cross-platform against purchases-kmp 3.6.0; the
 * mapping surface fills in once the RevenueCat project (API keys, products,
 * entitlements) exists — see findings "W3 RevenueCat / NEEDS HUMAN".
 */
class RevenueCatBillingRepository(
    private val initializer: RevenueCatInitializer,
) : BillingRepository {

    private val pending = MutableSharedFlow<PurchaseInfo>(extraBufferCapacity = 8)
    private val errors = MutableSharedFlow<BillingErrorCode>(extraBufferCapacity = 8)

    override val pendingPurchaseFlow: Flow<PurchaseInfo> = pending
    override val errorFlow: Flow<BillingErrorCode> = errors

    override fun queryProducts(ids: List<String>): Flow<List<BillingProduct>> = flow {
        if (!initializer.ensureConfigured()) {
            emit(emptyList())
            return@flow
        }
        val offerings = runCatching { Purchases.sharedInstance.awaitOfferings() }
            .onFailure { Napier.e(it) { "RevenueCat offerings failed" } }
            .getOrNull()
        val packages = offerings?.current?.availablePackages.orEmpty()
        emit(
            packages
                .mapNotNull { pkg ->
                    val key = pkg.planKey() ?: return@mapNotNull null
                    if (ids.isNotEmpty() && key !in ids) return@mapNotNull null
                    BillingProduct(
                        id = key,
                        title = pkg.storeProduct.title,
                        description = pkg.storeProduct.localizedDescription ?: "",
                        price = pkg.storeProduct.price.formatted,
                        // `defaultOption` is the option RevenueCat actually
                        // buys when `awaitPurchase` is called without naming
                        // one, and Play resolves it to the best offer this
                        // customer is eligible for. So a free-trial offer on
                        // the base plan shows up here as a pricing phase
                        // costing zero, and the badge tracks real eligibility
                        // rather than a hardcoded claim: someone who has
                        // already used the trial is not promised it again.
                        hasFreeTrial = pkg.storeProduct.defaultOption?.freePhase != null,
                    )
                },
        )
    }

    override suspend fun launchBillingFlow(
        activity: Any,
        productId: String,
        obfuscatedId: String?,
        replaceExisting: Boolean,
    ): PurchaseInfo? {
        if (!initializer.ensureConfigured()) {
            errors.tryEmit(BillingErrorCode.BILLING_UNAVAILABLE)
            return null
        }
        val pkg = runCatching { Purchases.sharedInstance.awaitOfferings() }
            .getOrNull()
            ?.let { offerings ->
                offerings.current?.availablePackages.orEmpty()
                    .plus(offerings.all.values.flatMap { it.availablePackages })
                    .firstOrNull { it.planKey() == productId || it.storeProduct.id == productId }
            }
        if (pkg == null) {
            Napier.e { "RC: product $productId not in offerings" }
            errors.tryEmit(BillingErrorCode.ITEM_UNAVAILABLE)
            return null
        }
        return try {
            val purchase = Purchases.sharedInstance.awaitPurchase(packageToPurchase = pkg)
            // The store's own product id (the App Store one on iOS), which is
            // what the platform analytics SDK looks the transaction up by.
            logStorePurchase(
                storeProductId = purchase.storeTransaction.productIds.firstOrNull()
                    ?: pkg.storeProduct.id,
            )
            PurchaseInfo(
                productId = productId,
                // Deliberately blank: the store transaction only exposes an
                // order id, which the legacy /billing/confirm cannot verify.
                // A blank token tells the paywall to await the webhook grant
                // instead (RevenueCat acknowledges the transaction itself).
                purchaseToken = "",
                acknowledged = true,
            )
        } catch (e: PurchasesTransactionException) {
            errors.tryEmit(
                if (e.userCancelled) BillingErrorCode.USER_CANCELED else e.toBillingError(),
            )
            null
        } catch (e: PurchasesException) {
            errors.tryEmit(e.toBillingError())
            null
        }
    }

    /**
     * Under RevenueCat, "reconcile" means pushing the store's owned purchases
     * into RC ([awaitSyncPurchases]) — the webhook then grants server-side, so
     * there is nothing for the legacy confirm loop to replay and this always
     * answers empty. This is also the migration bridge: a subscription bought
     * through the old Play path gets ingested by RC here on first keyed launch.
     */
    override suspend fun getOwnedPurchases(): List<PurchaseInfo> {
        if (!initializer.ensureConfigured()) return emptyList()
        val info = runCatching { Purchases.sharedInstance.awaitSyncPurchases() }
            .onFailure { Napier.w(it) { "RevenueCat syncPurchases failed" } }
            .getOrNull() ?: runCatching { Purchases.sharedInstance.awaitCustomerInfo() }
            .getOrNull()
        if (info != null) {
            Napier.i { "RC entitlements after sync: ${info.entitlements.active.keys}" }
        }
        return emptyList()
    }

    override suspend fun showSubscriptionStatusMessages(activity: Any): String? = null

    override fun clearPurchaseCache() {
        // Deliberately does not configure: with no SDK there is no cache to
        // invalidate, and this is called from paths that must stay cheap.
        if (!Purchases.isConfigured) return
        runCatching { Purchases.sharedInstance.invalidateCustomerInfoCache() }
    }
}

private fun PurchasesException.toBillingError(): BillingErrorCode = when (code) {
    PurchasesErrorCode.PurchaseCancelledError -> BillingErrorCode.USER_CANCELED
    PurchasesErrorCode.ProductNotAvailableForPurchaseError -> BillingErrorCode.ITEM_UNAVAILABLE
    PurchasesErrorCode.ProductAlreadyPurchasedError -> BillingErrorCode.ITEM_ALREADY_OWNED
    PurchasesErrorCode.NetworkError -> BillingErrorCode.NETWORK_ERROR
    PurchasesErrorCode.StoreProblemError -> BillingErrorCode.SERVICE_UNAVAILABLE
    PurchasesErrorCode.PaymentPendingError -> BillingErrorCode.ERROR
    PurchasesErrorCode.ConfigurationError -> BillingErrorCode.DEVELOPER_ERROR
    PurchasesErrorCode.PurchaseNotAllowedError -> BillingErrorCode.BILLING_UNAVAILABLE
    else -> BillingErrorCode.ERROR
}

/**
 * Store-agnostic plan key matching what the paywall queries and maps by:
 * the Play base-plan id for subscriptions and the one-time product id for
 * lifetime (see SubscriptionPlan). Resolved through the RevenueCat package
 * identifier so App Store product ids (pro_monthly_rusthub, …) land on the
 * same keys as Play's (rusthub_pro:pro-monthly, …).
 */
private fun Package.planKey(): String? = when (identifier) {
    "\$rc_monthly" -> "pro-monthly"
    "\$rc_annual" -> "pro-yearly"
    "\$rc_lifetime", "lifetime" -> "pro_lifetime"
    else -> storeProduct.id.substringAfter(':', storeProduct.id)
        .takeIf { it.isNotBlank() }
}
