@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.data.network.purchase.mapper

import pl.cuyer.rusthub.data.network.purchase.model.PurchaseInfoDto
import pl.cuyer.rusthub.data.network.purchase.model.PurchaseStateDto
import pl.cuyer.rusthub.data.network.purchase.model.SubscriptionStateDto
import pl.cuyer.rusthub.domain.model.ActiveSubscription
import pl.cuyer.rusthub.domain.model.SubscriptionState
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

fun PurchaseInfoDto.toDomain(): ActiveSubscription? {
    val subItem = subscriptionInfo?.lineItems?.firstOrNull()
    val prodItem = productInfo?.productLineItems?.firstOrNull()
    val id =
        subItem?.offerDetails?.basePlanId ?: subItem?.productId ?: prodItem?.productId
            ?: productInfo?.productId
    val plan =
        SubscriptionPlan.entries.firstOrNull { it.basePlanId == id || it.productId == id }
    val expiry = subItem?.expiryTime ?: expiryTime
    val expiration = expiry?.let { runCatching { Instant.parse(it) }.getOrNull() }
    val state =
        subscriptionInfo?.subscriptionState?.toDomain() ?: subscriptionState?.toDomain()
            ?: productInfo?.purchaseStateContext?.purchaseState?.toDomain()
            ?: SubscriptionState.UNSPECIFIED
    // A record past its expiry grants nothing no matter what state the server
    // last stored — covers the window before an EXPIRED notification lands.
    val effectiveState =
        if (expiration != null && expiration < Clock.System.now()) SubscriptionState.EXPIRED
        else state
    return plan?.let { ActiveSubscription(it, expiration, effectiveState) }
}

fun List<PurchaseInfoDto>.toBestActiveSubscription(): ActiveSubscription? {
    return mapNotNull { it.toDomain() }
        .maxWithOrNull(::compareActiveSubscriptions)
}

fun SubscriptionStateDto.toDomain(): SubscriptionState = when (this) {
    SubscriptionStateDto.ACTIVE -> SubscriptionState.ACTIVE
    SubscriptionStateDto.PAUSED -> SubscriptionState.PAUSED
    SubscriptionStateDto.IN_GRACE_PERIOD -> SubscriptionState.IN_GRACE_PERIOD
    SubscriptionStateDto.ON_HOLD -> SubscriptionState.ON_HOLD
    SubscriptionStateDto.CANCELED -> SubscriptionState.CANCELED
    SubscriptionStateDto.EXPIRED -> SubscriptionState.EXPIRED
    SubscriptionStateDto.PENDING -> SubscriptionState.PENDING
    SubscriptionStateDto.UNSPECIFIED -> SubscriptionState.UNSPECIFIED
    // Access continues until the scheduled pause actually starts.
    SubscriptionStateDto.PAUSE_SCHEDULED -> SubscriptionState.ACTIVE
}

fun PurchaseStateDto.toDomain(): SubscriptionState = when (this) {
    PurchaseStateDto.PURCHASED -> SubscriptionState.ACTIVE
    PurchaseStateDto.PENDING -> SubscriptionState.PENDING
    PurchaseStateDto.CANCELED -> SubscriptionState.CANCELED
    PurchaseStateDto.UNSPECIFIED -> SubscriptionState.UNSPECIFIED
}

private fun compareActiveSubscriptions(
    left: ActiveSubscription,
    right: ActiveSubscription,
): Int {
    val adFreeCompare = left.grantsAdFreeAccess().compareTo(right.grantsAdFreeAccess())
    if (adFreeCompare != 0) return adFreeCompare

    val lifetimeCompare = (left.expiration == null).compareTo(right.expiration == null)
    if (lifetimeCompare != 0) return lifetimeCompare

    val leftExpiration = left.expiration ?: return 0
    val rightExpiration = right.expiration ?: return 0
    return leftExpiration.compareTo(rightExpiration)
}
