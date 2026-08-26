package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.PurchaseReconcileResult
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

/**
 * Replays store-owned purchases the backend may never have seen: purchases
 * completing while the app was dead, pending payments that settled later, or
 * confirm calls lost to process death. The purchase listener alone cannot
 * cover those, so this runs at startup and when the paywall opens.
 *
 * By default only tokens that still need server attention are sent —
 * everything else would be a redundant round trip on every launch. A manual
 * "restore purchases" pass sets [force] to re-confirm every owned purchase,
 * so a user can recover from stale server state on demand.
 */
class ReconcilePurchasesUseCase(
    private val billingRepository: BillingRepository,
    private val confirmPurchaseUseCase: ConfirmPurchaseUseCase,
    private val getUserUseCase: GetUserUseCase,
) {
    suspend operator fun invoke(force: Boolean = false): PurchaseReconcileResult {
        val user = getUserUseCase().first() ?: return PurchaseReconcileResult.NOTHING
        val owned = billingRepository.getOwnedPurchases()
        val needsConfirm = owned.filter { purchase ->
            !purchase.pending && !purchase.suspended &&
                (force || !purchase.acknowledged || !user.subscribed)
        }
        var confirmed = false
        needsConfirm.forEach { purchase ->
            val productId = purchase.productId
                .takeIf { it == SubscriptionPlan.LIFETIME.productId }
            confirmPurchaseUseCase(purchase.purchaseToken, productId).collectLatest { result ->
                if (result is Result.Success) confirmed = true
            }
        }
        return when {
            confirmed -> PurchaseReconcileResult.CONFIRMED
            owned.any { it.suspended } -> PurchaseReconcileResult.SUSPENDED_FOUND
            owned.any { it.pending } -> PurchaseReconcileResult.PENDING_FOUND
            else -> PurchaseReconcileResult.NOTHING
        }
    }
}
