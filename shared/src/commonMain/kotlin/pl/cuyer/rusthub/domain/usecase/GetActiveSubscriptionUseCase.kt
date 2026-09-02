package pl.cuyer.rusthub.domain.usecase

import com.revenuecat.purchases.kmp.models.CustomerInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.billing.RevenueCatEntitlementSync
import pl.cuyer.rusthub.data.billing.RevenueCatInitializer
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
 *
 * Collecting this is also what brings RevenueCat up: the SDK is no longer
 * configured during startup, so the paywall and Settings — the screens that
 * actually care about entitlements — trigger bring-up on subscribe. The kick
 * is deliberately fire-and-forget, so the first emission is still the cached
 * value (`null` until RevenueCat answers) rather than waiting on the SDK.
 * `first()` callers therefore behave exactly as they did before.
 */
class GetActiveSubscriptionUseCase(
    private val entitlementSync: RevenueCatEntitlementSync,
    private val initializer: RevenueCatInitializer,
) {
    @OptIn(ExperimentalTime::class)
    operator fun invoke(): Flow<Result<ActiveSubscription?>> =
        entitlementSync.customerInfo
            .onStart { initializer.ensureConfiguredAsync() }
            .map { info ->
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
            // A granted entitlement never renews and always carries an expiry
            // (a "lifetime" grant is dated two centuries out), which the
            // renewal test below would read as a cancelled subscription.
            state = if (isGranted(entitlement.productIdentifier) ||
                entitlement.willRenew || expiration == null
            ) {
                SubscriptionState.ACTIVE
            } else {
                // Still entitled, auto-renew off: keep benefits until expiry.
                SubscriptionState.CANCELED
            },
        )
    }

    /**
     * Entitlements granted from the RevenueCat dashboard or REST API carry a
     * synthetic product id, `rc_promo_<entitlement>_<duration>`, that matches
     * no store product. Without this the App Review demo account, which is
     * entitled that way, showed as free.
     */
    private fun isGranted(productId: String): Boolean = productId.startsWith(RC_PROMO_PREFIX)

    private fun resolveGrantedPlan(productId: String): SubscriptionPlan? {
        if (!isGranted(productId)) return null
        return when (productId.substringAfterLast('_')) {
            "lifetime" -> SubscriptionPlan.LIFETIME
            "yearly" -> SubscriptionPlan.YEARLY
            // daily, weekly, monthly, three_month, six_month, ...: the closest
            // plan the UI can name; the expiry carries the real end date.
            else -> SubscriptionPlan.MONTHLY
        }
    }

    private fun resolvePlan(productId: String, planId: String?): SubscriptionPlan? {
        resolveGrantedPlan(productId)?.let { return it }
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

private const val RC_PROMO_PREFIX = "rc_promo_"
