package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.ktx.awaitCustomerInfo
import com.revenuecat.purchases.kmp.ktx.awaitOfferings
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
class RevenueCatBillingRepository : BillingRepository {

    private val purchases = MutableSharedFlow<PurchaseInfo>(extraBufferCapacity = 8)
    private val pending = MutableSharedFlow<PurchaseInfo>(extraBufferCapacity = 8)
    private val errors = MutableSharedFlow<BillingErrorCode>(extraBufferCapacity = 8)

    override val purchaseFlow: Flow<PurchaseInfo> = purchases
    override val pendingPurchaseFlow: Flow<PurchaseInfo> = pending
    override val errorFlow: Flow<BillingErrorCode> = errors

    override fun queryProducts(ids: List<String>): Flow<List<BillingProduct>> = flow {
        val offerings = runCatching { Purchases.sharedInstance.awaitOfferings() }
            .onFailure { Napier.e(it) { "RevenueCat offerings failed" } }
            .getOrNull()
        val packages = offerings?.current?.availablePackages.orEmpty()
        emit(
            packages
                .filter { ids.isEmpty() || it.storeProduct.id in ids }
                .map { pkg ->
                    BillingProduct(
                        id = pkg.storeProduct.id,
                        title = pkg.storeProduct.title,
                        description = pkg.storeProduct.localizedDescription ?: "",
                        price = pkg.storeProduct.price.formatted,
                    )
                },
        )
    }

    override suspend fun launchBillingFlow(
        activity: Any,
        productId: String,
        obfuscatedId: String?,
        replaceExisting: Boolean,
    ) {
        Napier.e { "RevenueCatBillingRepository.launchBillingFlow: not yet wired (no RC project)" }
        errors.tryEmit(BillingErrorCode.DEVELOPER_ERROR)
    }

    override suspend fun getOwnedPurchases(): List<PurchaseInfo> {
        val info = runCatching { Purchases.sharedInstance.awaitCustomerInfo() }
            .onFailure { Napier.e(it) { "RevenueCat customerInfo failed" } }
            .getOrNull() ?: return emptyList()
        Napier.d { "RC entitlements: ${info.entitlements.active.keys}" }
        return emptyList()
    }

    override suspend fun showSubscriptionStatusMessages(activity: Any): String? = null

    override fun clearPurchaseCache() {
        runCatching { Purchases.sharedInstance.invalidateCustomerInfoCache() }
    }
}
