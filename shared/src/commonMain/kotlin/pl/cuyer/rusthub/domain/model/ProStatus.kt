package pl.cuyer.rusthub.domain.model

/**
 * Whether the signed-in account is entitled to PRO features.
 *
 * The backend is the single source of truth for entitlement: it is the side
 * that receives the store webhooks, that revokes on expiry, and that enforces
 * the same limits server-side. Its answer arrives as [User.subscribed] and is
 * persisted on the local auth row, so it is readable from the database before
 * the first frame — unlike the RevenueCat entitlement stream, which is only a
 * sync signal and answers `null` until the SDK has been configured and has
 * completed a round trip.
 *
 * [UNKNOWN] is deliberately a third state rather than a `false`. "No account
 * row yet" is not "this user is on the free tier"; conflating the two is what
 * lets a transient gap lock a paying user out of what they bought.
 */
enum class ProStatus {
    /** The backend says this account is subscribed. */
    PRO,

    /** The backend says this account is not subscribed. */
    FREE,

    /** No account row to read a verdict from — treat as unresolved. */
    UNKNOWN,
    ;

    /** True once the backend's answer is actually known, either way. */
    val isResolved: Boolean get() = this != UNKNOWN

    /**
     * Fails **open**: an unresolved verdict grants the feature.
     *
     * A network blip, a cache miss or a row that has not landed yet must never
     * take away something the user paid for. The backend re-checks every gated
     * call anyway, so the worst case of failing open is a request the server
     * rejects — as against the worst case of failing closed, which is a
     * subscriber staring at a paywall for a feature they already own.
     */
    val grantsProFeatures: Boolean get() = this != FREE
}

/**
 * The PRO verdict for a user row, or [ProStatus.UNKNOWN] when there is none.
 *
 * Every feature gate goes through here so there is exactly one answer to "is
 * this user PRO" in the app, and exactly one place it comes from.
 */
fun User?.proStatus(): ProStatus = when {
    this == null -> ProStatus.UNKNOWN
    subscribed -> ProStatus.PRO
    else -> ProStatus.FREE
}
