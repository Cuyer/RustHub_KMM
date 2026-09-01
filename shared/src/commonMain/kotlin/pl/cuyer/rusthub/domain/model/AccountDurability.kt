package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

/**
 * Whether an anonymous account still has a deletion deadline.
 *
 * Replaces reading the access token's `exp` claim. That worked only by coincidence -
 * the guest JWT lifetime and the account deadline happened to be minted from the same
 * config value - and stopped being true the moment a guest followed a server, which
 * makes the account permanent server-side while the token keeps expiring on schedule.
 * The UI therefore told permanent accounts they had days left, forever, and could
 * never say the opposite.
 *
 * [Unknown] is the honest state before the server has been asked: it renders nothing
 * rather than guessing. It closes on the next `/auth/refresh`, `/auth/anonymous` or
 * `/me`.
 */
@Immutable
enum class AccountDurability {
    Unknown,
    Expiring,
    Permanent,
}
