@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.data.network.purchase.mapper

import pl.cuyer.rusthub.data.network.purchase.model.OfferDetailsDto
import pl.cuyer.rusthub.data.network.purchase.model.PurchaseInfoDto
import pl.cuyer.rusthub.data.network.purchase.model.SubscriptionLineItemDto
import pl.cuyer.rusthub.data.network.purchase.model.SubscriptionPurchaseInfoDto
import pl.cuyer.rusthub.data.network.purchase.model.SubscriptionStateDto
import pl.cuyer.rusthub.domain.model.SubscriptionState
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.ExperimentalTime

class PurchaseNetworkMapperTest {
    @Test
    fun choosesAdFreeCanceledRecordOverExpiredFirstRecord() {
        val subscription = listOf(
            subscriptionPurchase(
                state = SubscriptionStateDto.EXPIRED,
                expiryTime = "2036-01-01T00:00:00Z",
            ),
            subscriptionPurchase(
                state = SubscriptionStateDto.CANCELED,
                expiryTime = "2036-06-01T00:00:00Z",
            ),
        ).toBestActiveSubscription()

        val selected = assertNotNull(subscription)
        assertEquals(SubscriptionState.CANCELED, selected.state)
        assertTrue(selected.grantsAdFreeAccess())
    }

    @Test
    fun choosesLatestAdFreeRecordWhenMultipleRecordsGrantAccess() {
        val subscription = listOf(
            subscriptionPurchase(
                state = SubscriptionStateDto.CANCELED,
                expiryTime = "2036-06-01T00:00:00Z",
            ),
            subscriptionPurchase(
                state = SubscriptionStateDto.ACTIVE,
                expiryTime = "2036-12-01T00:00:00Z",
            ),
        ).toBestActiveSubscription()

        val selected = assertNotNull(subscription)
        assertEquals(SubscriptionState.ACTIVE, selected.state)
        assertEquals(
            "2036-12-01T00:00:00Z",
            selected.expiration.toString(),
        )
    }

    private fun subscriptionPurchase(
        state: SubscriptionStateDto,
        expiryTime: String,
        basePlanId: String = SubscriptionPlan.MONTHLY.basePlanId!!,
    ): PurchaseInfoDto {
        return PurchaseInfoDto(
            token = "$state-$expiryTime",
            username = "user",
            subscriptionInfo = SubscriptionPurchaseInfoDto(
                subscriptionState = state,
                lineItems = listOf(
                    SubscriptionLineItemDto(
                        productId = SubscriptionPlan.SUBSCRIPTION_ID,
                        expiryTime = expiryTime,
                        offerDetails = OfferDetailsDto(basePlanId = basePlanId),
                    ),
                ),
            ),
        )
    }
}
