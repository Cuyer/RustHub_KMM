package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

/**
 * Free-plan ceilings as reported by the API.
 *
 * All three are enforced server-side, so these are the numbers to show and to
 * check against. [FreeTierLimits] supplies the fallback used before the first
 * successful fetch and while offline - the client check is a courtesy that
 * saves a round trip, not the authority.
 */
@Immutable
data class AppLimits(
    val favourites: Int = FreeTierLimits.FAVOURITES,
    val subscriptions: Int = FreeTierLimits.NOTIFICATIONS,
    val raids: Int = FreeTierLimits.RAIDS,
)
