@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

class ActiveSubscriptionTest {
    @Test
    fun adFreeStatesGrantAccess() {
        listOf(
            SubscriptionState.ACTIVE,
            SubscriptionState.IN_GRACE_PERIOD,
            SubscriptionState.CANCELED,
        ).forEach { state ->
            assertTrue(subscription(state).grantsAdFreeAccess(), "$state should grant ad-free access")
        }
    }

    @Test
    fun nonEntitledStatesDoNotGrantAccess() {
        listOf(
            SubscriptionState.EXPIRED,
            // Play suspends benefits during a pause and the backend revokes
            // access, so the client must agree — see grantsAdFreeAccess.
            SubscriptionState.PAUSED,
            SubscriptionState.ON_HOLD,
            SubscriptionState.PENDING,
            SubscriptionState.UNSPECIFIED,
        ).forEach { state ->
            assertFalse(subscription(state).grantsAdFreeAccess(), "$state should not grant ad-free access")
        }
    }

    private fun subscription(state: SubscriptionState): ActiveSubscription {
        return ActiveSubscription(
            plan = SubscriptionPlan.MONTHLY,
            expiration = null,
            state = state,
        )
    }
}
