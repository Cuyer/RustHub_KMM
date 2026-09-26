package pl.cuyer.rusthub.domain.exception

import pl.cuyer.rusthub.domain.model.AppCheckFailureReason

/**
 * The request was never sent because no App Check token could be attached.
 *
 * Extends [ConnectivityException] on purpose: every existing "we couldn't reach
 * the backend, keep showing cached data" check (sync coordinators, the raid
 * view models) should keep treating this the same way it treated the
 * [NetworkUnavailableException] this replaces. What changes is only the copy the
 * user gets — [reason] is what `toUserMessage` maps on.
 */
class AppCheckUnavailableException(
    val reason: AppCheckFailureReason,
    message: String,
    /**
     * The provider's diagnostic for this failure, verbatim. `isWorthReporting`
     * reads it where one reason covers two populations.
     */
    val detail: String = "",
) : ConnectivityException(message)
