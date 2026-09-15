package pl.cuyer.rusthub.domain.repository.purchase

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.BillingErrorCode
import pl.cuyer.rusthub.domain.model.BillingProduct
import pl.cuyer.rusthub.domain.model.PurchaseInfo

interface BillingRepository {
    /** Purchases the store reported as PENDING; UI should explain, never grant. */
    val pendingPurchaseFlow: Flow<PurchaseInfo>
    val errorFlow: Flow<BillingErrorCode>
    fun queryProducts(ids: List<String>): Flow<List<BillingProduct>>

    /**
     * @param replaceExisting switch base plans of an already-owned subscription
     * instead of buying it a second time (which the store rejects).
     * @return the purchase once the store has completed it, or null when it did
     * not (cancelled, unavailable, failed - the reason goes to [errorFlow]).
     * Handed back to the one caller that launched it: the shared purchase stream
     * this replaces reached every live paywall, and each of them handled, and
     * counted, the same purchase.
     */
    suspend fun launchBillingFlow(
        activity: Any,
        productId: String,
        obfuscatedId: String?,
        replaceExisting: Boolean = false,
    ): PurchaseInfo?

    /** Purchases currently owned per the store, regardless of how the app learned of them. */
    suspend fun getOwnedPurchases(): List<PurchaseInfo>

    /**
     * Lets the store surface its own transactional messages (grace period,
     * account hold, opt-in price increase) over the given activity.
     *
     * @return the purchase token when the store reports the subscription state
     * changed as a result, so the caller can re-confirm it with the backend.
     */
    suspend fun showSubscriptionStatusMessages(activity: Any): String?
    fun clearPurchaseCache()
}
