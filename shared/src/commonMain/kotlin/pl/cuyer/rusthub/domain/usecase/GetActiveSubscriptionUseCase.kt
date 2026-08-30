package pl.cuyer.rusthub.domain.usecase

import com.revenuecat.purchases.kmp.models.CustomerInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.billing.RevenueCatEntitlementSync
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.SubscriptionState
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The active subscription as RevenueCat reports it — the entitlement stream
 * updates the instant a purchase, restore or transfer lands, so screens react
 * without waiting for a backend round-trip. (The backend keeps its own
 * webhook-maintained flag for server-enforced limits; this is the client's
 * live view.) Emits continuously: collectors see later entitlement changes.
 */
class GetActiveSubscriptionUseCase(
    private val entitlementSync: RevenueCatEntitlementSync,
) {
    @OptIn(ExperimentalTime::class)
    operator fun invoke(): Flow<Result<ActiveSubscription?>> =
        entitlementSync.customerInfo.map { info ->
            Result.Success(info?.toActiveSubscription())
        }

    @OptIn(ExperimentalTime::class)
    private fun CustomerInfo.toActiveSubscription(): ActiveSubscription? {
        val entitlement = entitlements.active.values.firstOrNull() ?: return null
        val plan = resolvePlan(
            productId = entitlement.productIdentifier,
            planId = entitlement.productPlanIdentifier,
        ) ?: return null
        val expiration = entitlement.expirationDateMillis
            ?.let(Instant::fromEpochMilliseconds)
        return ActiveSubscription(
            plan = plan,
            expiration = expiration,
            state = if (entitlement.willRenew || expiration == null) {
                SubscriptionState.ACTIVE
            } else {
                // Still entitled, auto-renew off: keep benefits until expiry.
                SubscriptionState.CANCELED
            },
        )
    }

    private fun resolvePlan(productId: String, planId: String?): SubscriptionPlan? {
        SubscriptionPlan.entries.firstOrNull {
            it.basePlanId != null && it.basePlanId == planId
        }?.let { return it }
        SubscriptionPlan.entries.firstOrNull { it.productId == productId }?.let { return it }
        // App Store product ids differ from Play's; map them explicitly.
        return when (productId) {
            "pro_monthly_rusthub" -> SubscriptionPlan.MONTHLY
            "pro_yearly_rusthub" -> SubscriptionPlan.YEARLY
            "pro_lifetime_rusthub" -> SubscriptionPlan.LIFETIME
            else -> null
        }
    }
}
