package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.time.ExperimentalTime
import kotlin.time.Instant


@OptIn(ExperimentalTime::class)
@Immutable
data class ActiveSubscription(
    val plan: SubscriptionPlan,
    val expiration: Instant?,
    val state: SubscriptionState
)

fun ActiveSubscription?.grantsAdFreeAccess(): Boolean {
    return when (this?.state) {
        // PAUSED deliberately excluded: Play suspends benefits during a pause
        // and the backend revokes access, so the client must agree.
        SubscriptionState.ACTIVE,
        SubscriptionState.IN_GRACE_PERIOD,
        SubscriptionState.CANCELED -> true
        else -> false
    }
}

