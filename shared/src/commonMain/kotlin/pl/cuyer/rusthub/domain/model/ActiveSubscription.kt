package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan

import kotlin.time.ExperimentalTime


@OptIn(ExperimentalTime::class)
@Immutable
data class ActiveSubscription(
    val plan: SubscriptionPlan,
    val expiration: Instant?,
    val state: SubscriptionState
)

fun ActiveSubscription?.grantsAdFreeAccess(): Boolean {
    return when (this?.state) {
        SubscriptionState.ACTIVE,
        SubscriptionState.IN_GRACE_PERIOD,
        SubscriptionState.PAUSED,
        SubscriptionState.CANCELED -> true
        else -> false
    }
}

