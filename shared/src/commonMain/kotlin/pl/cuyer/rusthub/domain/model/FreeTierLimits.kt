package pl.cuyer.rusthub.domain.model

/**
 * Fallback free-plan ceilings.
 *
 * These are **not** authoritative. The API owns all three limits and reports
 * them via `GET /config/limits`; [AppLimits] carries the fetched values and is
 * what the UI and the client-side checks actually use.
 *
 * These constants only apply before the first successful fetch and while
 * offline, so raising a limit is a deployment change rather than an app
 * release. Keep them roughly in step with the deployment anyway, since a first
 * run on a bad network shows them.
 */
object FreeTierLimits {
    const val RAIDS = 1
    const val FAVOURITES = 1
    const val NOTIFICATIONS = 1
}
