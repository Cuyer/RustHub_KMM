package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable

/**
 * What the Settings screen should say about a guest account's lifetime.
 *
 * Presentation-side mirror of [pl.cuyer.rusthub.domain.model.AccountDurability], with
 * the expiry already formatted for display. Kept as a sealed type so the illegal
 * combination - "expiring, but no date" - cannot be constructed.
 */
@Immutable
sealed interface AnonymousAccountStatus {
    /** Not a guest, or the server has not told us yet. Renders nothing. */
    data object Unknown : AnonymousAccountStatus

    /** The account has been made permanent by a follow, a raid or a subscription. */
    data object Permanent : AnonymousAccountStatus

    data class ExpiresIn(val formatted: String) : AnonymousAccountStatus
}
