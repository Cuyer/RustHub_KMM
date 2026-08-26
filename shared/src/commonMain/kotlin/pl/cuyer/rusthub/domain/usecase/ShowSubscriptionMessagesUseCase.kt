package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository

/**
 * Lets Google Play surface its own transactional messages — grace-period and
 * account-hold payment fixes, and (since PBL 9.0) opt-in price-increase
 * confirmations — over the current activity. Play decides whether anything
 * needs showing, so calling this on every app foreground is cheap.
 *
 * When Play reports the subscription state changed as a result, the returned
 * token goes through the regular confirm pipeline so the backend refreshes
 * entitlement immediately instead of waiting for the next RTDN.
 */
class ShowSubscriptionMessagesUseCase(
    private val billingRepository: BillingRepository,
    private val confirmPurchaseUseCase: ConfirmPurchaseUseCase,
) {
    suspend operator fun invoke(activity: Any) {
        val token = billingRepository.showSubscriptionStatusMessages(activity) ?: return
        confirmPurchaseUseCase(token, null).collectLatest { }
    }
}
