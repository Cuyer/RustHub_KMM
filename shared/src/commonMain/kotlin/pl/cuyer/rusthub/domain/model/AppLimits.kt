package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

/**
 * Free-plan ceilings as reported by the API.
 *
 * Favourites and subscriptions are enforced server-side, so these are the only
 * trustworthy numbers to show the user. [FreeTierLimits] supplies the fallback
 * used before the first successful fetch and while offline.
 *
 * Raids are absent on purpose: nothing server-side enforces them, so that limit
 * stays a client constant.
 */
@Immutable
data class AppLimits(
    val favourites: Int = FreeTierLimits.FAVOURITES,
    val subscriptions: Int = FreeTierLimits.NOTIFICATIONS,
)
