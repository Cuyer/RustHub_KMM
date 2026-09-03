package pl.cuyer.rusthub.data.billing

import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesDelegate
import com.revenuecat.purchases.kmp.ktx.awaitCustomerInfo
import com.revenuecat.purchases.kmp.models.CustomerInfo
import com.revenuecat.purchases.kmp.models.PurchasesError
import com.revenuecat.purchases.kmp.models.StoreTransaction
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource

/**
 * Streams RevenueCat customer info into the app and mirrors an *upgrade* onto
 * the local auth row's `subscribed` flag, so the account chip, feature gates
 * and ad suppression react the moment a purchase lands instead of waiting for
 * the webhook to make its way back through `/me`.
 *
 * Strictly one-directional: this may only ever write `true`. The backend is
 * the source of truth for entitlement and the only thing allowed to take it
 * away — an empty entitlement set here usually just means RevenueCat has not
 * answered yet, or is still on its anonymous pre-login customer.
 */
class RevenueCatEntitlementSync(
    private val authDataSource: AuthDataSource,
) : PurchasesDelegate {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _customerInfo = MutableStateFlow<CustomerInfo?>(null)

    /** Latest customer info; null until RevenueCat delivers the first one. */
    val customerInfo: StateFlow<CustomerInfo?> = _customerInfo.asStateFlow()

    fun start() {
        Purchases.sharedInstance.delegate = this
        scope.launch {
            runCatching { Purchases.sharedInstance.awaitCustomerInfo() }
                .onSuccess { onCustomerInfoUpdated(it) }
                .onFailure { Napier.w(it) { "Initial customerInfo fetch failed" } }
        }
    }

    override fun onCustomerInfoUpdated(customerInfo: CustomerInfo) {
        _customerInfo.value = customerInfo
        // Upgrade-only: an empty entitlement set may just mean RevenueCat is
        // still on its anonymous pre-login customer, and must not stomp a
        // server-granted subscription. Downgrades stay the server's call
        // (webhook EXPIRATION -> profile refresh).
        if (customerInfo.entitlements.active.isEmpty()) return
        scope.launch {
            runCatching { authDataSource.updateSubscribed(true) }
                .onFailure { Napier.e(it) { "Entitlement mirror failed" } }
        }
    }

    override fun onPurchasePromoProduct(
        product: com.revenuecat.purchases.kmp.models.StoreProduct,
        startPurchase: (
            onError: (error: PurchasesError, userCancelled: Boolean) -> Unit,
            onSuccess: (storeTransaction: StoreTransaction, customerInfo: CustomerInfo) -> Unit,
        ) -> Unit,
    ) {
        // Promoted App Store purchases are not offered; nothing to start.
    }
}
