package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class PurchaseInfo(
    val productId: String,
    val purchaseToken: String,
    /** Payment not completed yet (e.g. cash payment); entitlement must not be granted. */
    val pending: Boolean = false,
    /** Whether Play already has the purchase acknowledged (server-side ack happened). */
    val acknowledged: Boolean = false,
    /** Subscription suspended over a payment issue; no entitlement until the user fixes it. */
    val suspended: Boolean = false,
)
