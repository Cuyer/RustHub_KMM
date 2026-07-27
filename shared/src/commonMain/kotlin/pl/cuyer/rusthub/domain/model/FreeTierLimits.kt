package pl.cuyer.rusthub.domain.model

/**
 * Free-plan ceilings.
 *
 * Only [RAIDS] is authoritative here. Favourites and notifications are enforced
 * by the backend (`FAVOURITES_LIMIT` / `SUBSCRIPTIONS_LIMIT`), and the values
 * below exist purely so the subscription comparison table can state a number —
 * they are **not** what the API checks.
 *
 * That means these can drift from the deployed config. The durable fix is for
 * the server to report its limits in the user payload; that needs a Room
 * migration to persist them, so it is deliberately not done here.
 */
object FreeTierLimits {
    /**
     * Enforced client-side only — the backend has no raid limit at all
     * (`RaidLimitException` exists in the client's error mapper but nothing
     * server-side ever throws it).
     */
    const val RAIDS = 2

    /** Must match `FAVOURITES_LIMIT` in the backend deployment. */
    const val FAVOURITES = 5

    /** Must match `SUBSCRIPTIONS_LIMIT` in the backend deployment. */
    const val NOTIFICATIONS = 3
}
