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
    // In step with the deployment as of 2026-08-31: RAIDS_LIMIT=3,
    // FAVOURITES_LIMIT=100, SUBSCRIPTIONS_LIMIT=100. Following a server is the
    // activation event and the wipe alert rides on it, so the follow ceilings
    // are set where no real user reaches them rather than where they gate. A
    // stale 1 here is worse than a stale 100: it makes a cold first run both
    // show and enforce a cap the server does not have.
    const val RAIDS = 3
    const val FAVOURITES = 100
    const val NOTIFICATIONS = 100
}
