package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.domain.model.ProStatus
import pl.cuyer.rusthub.domain.model.proStatus

/**
 * The one read surface for "is this user PRO", sourced from the backend flag
 * carried on the local auth row ([pl.cuyer.rusthub.domain.model.User.subscribed]).
 *
 * Every feature gate reads this rather than the RevenueCat entitlement stream.
 * RevenueCat stays a *sync signal*: it tells the app (and, through its webhook,
 * the backend) that a purchase, restore or transfer happened, and it mirrors an
 * upgrade onto the same row — but it never decides entitlement, and it never
 * downgrades. Plan detail (which plan, when it expires, where to manage it) is
 * still read from RevenueCat, because the backend flag is a boolean.
 *
 * Emits continuously and de-duplicates, so a collector reacts to a `/me`
 * refresh or a purchase mirror without re-subscribing.
 */
class GetProStatusUseCase(
    private val getUserUseCase: GetUserUseCase,
) {
    operator fun invoke(): Flow<ProStatus> = getUserUseCase()
        .map { user -> user.proStatus() }
        .distinctUntilChanged()
}
