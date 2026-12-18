package pl.cuyer.rusthub.domain.model

/**
 * Why a device-integrity (App Check) token could not be minted.
 *
 * The point of this enum is that "no token" is not one failure — it is a family
 * of them, and they need different copy. A device with no Google Play at all
 * (common on mainland-China ROMs and on sideloaded installs) and a device that
 * simply lost Wi-Fi mid-request both produced the same "Network error. Please
 * check your connection." before this existed, which is how a user with a
 * perfectly good connection ends up unable to log in and with nothing to act on.
 *
 * Values are deliberately coarse: one entry per *thing the user can do about
 * it*, not one per SDK error code. Several Play Integrity codes collapse into
 * each entry, and the raw code still travels in [AppCheckTokenResult.Failure.detail]
 * for the logs.
 */
enum class AppCheckFailureReason(
    /**
     * Stable identifier for logs, Crashlytics breadcrumbs and analytics
     * parameters. Spelled out rather than derived from [name] because R8 is
     * free to rename enum constants in release builds, which is precisely
     * where these diagnostics have to be readable.
     */
    val code: String,
) {
    /** Play Store missing or too old to serve Play Integrity. */
    PLAY_STORE_MISSING("play_store_missing"),

    /** Play Store present but no Google account is signed in. */
    PLAY_STORE_ACCOUNT_MISSING("play_store_account_missing"),

    /** Play services missing or too old. */
    PLAY_SERVICES_MISSING("play_services_missing"),

    /**
     * Play Integrity itself is unreachable on this device — the API is not
     * available, or the Play Store service could not be bound. Distinct from
     * [PLAY_STORE_MISSING] because the store may well be installed.
     */
    INTEGRITY_API_UNAVAILABLE("integrity_api_unavailable"),

    /**
     * Play cannot vouch for this install: the package is unknown to it or the
     * UID does not match. Sideloaded builds and cloned/dual-app containers land
     * here, both of which are widespread wherever the Play Store is not the
     * usual distribution channel.
     */
    APP_INSTALL_UNVERIFIED("app_install_unverified"),

    /**
     * Google's attestation endpoints could not be reached.
     *
     * Two populations land here, and only the detail string tells them apart.
     * A network that blocks Google — the mainland-China shape — fails
     * attestation while the app's own API traffic is fine. Far more often in
     * production it is a plain broken connection: a VPN tunnel that dropped,
     * a radio still reconnecting after the app was resumed. Attestation is
     * the first hop on every request path, so it is the one that gets named,
     * and the same sessions fail DNS for `api.rusthub.me` a second later.
     * Neither is a defect in the app, which is why this is not reported as a
     * non-fatal; see `isWorthReporting`.
     */
    ATTESTATION_UNREACHABLE("attestation_unreachable"),

    /** Device-level throttling; a later attempt will work, an immediate one won't. */
    RATE_LIMITED("rate_limited"),

    /** Server-side/project misconfiguration. Nothing the user can do. */
    CONFIGURATION("configuration"),

    /**
     * The budget ran out and the mint was **not** still running — the SDK had
     * already settled without handing us a token. Distinct from [PREPARING],
     * which is the far more common shape of a budget expiry.
     */
    TIMEOUT("timeout"),

    /**
     * The budget ran out while attestation was still in progress. Nothing is
     * wrong with the device, the network, or the install: the mint is simply
     * slower than one request is willing to wait for.
     *
     * Play Integrity is three sequential round trips and its middle leg alone
     * was measured at 7.3 s and 2.7 s on a Galaxy A53, so this is an ordinary
     * outcome on a cold token, not an error state. The mint keeps running and
     * its token lands in the SDK's cache, so the next request usually resolves
     * App Check in ~0 ms — which is why this must never open a cooldown, be
     * reported as a crash, or be dressed up as a device problem.
     *
     * Also the outcome when the wait itself was suspended: a request frozen in
     * the background alongside its process resumes with its budget long gone
     * and nothing to blame, and `AppCheckPlugin` files it here rather than as
     * a [TIMEOUT].
     */
    PREPARING("preparing"),

    /**
     * The backend refused the token — twice, or once with no fresh one to be
     * had — so this is its verdict, not a device problem: a token that expired
     * in transit, a signing key the server has not fetched yet, clock skew.
     * Produced only by the resend path in `AppCheckPlugin`, never by a
     * provider, which is why [isTransient] does not list it.
     */
    REJECTED("rejected"),

    /** Classified as nothing more specific. */
    UNKNOWN("unknown"),
    ;

    /**
     * Whether retrying inside the provider has any chance of a different
     * answer. A missing Play Store will still be missing in one second, so
     * retrying it only delays the error the user needs to see.
     *
     * [PREPARING] is excluded for a different reason: it can only be produced
     * by the budget being exhausted, so by construction there is nothing left
     * to retry with.
     */
    val isTransient: Boolean
        get() = this == ATTESTATION_UNREACHABLE || this == UNKNOWN
}

/** Outcome of an [pl.cuyer.rusthub.util.AppCheckTokenProvider] token request. */
sealed interface AppCheckTokenResult {
    data class Success(val token: String) : AppCheckTokenResult

    /**
     * The budget expired while the mint was still running.
     *
     * A third outcome rather than a [Failure] because it is not one: giving up
     * on the wait cancels our coroutine and nothing else. The SDK hands every
     * concurrent caller the same in-flight task and caches whatever that task
     * eventually mints, so an abandoned wait *warms* the token for the next
     * caller instead of wasting it.
     *
     * The current request still cannot be sent — the backend answers a request
     * with no App Check header with a 403 before routing, so sending it bare
     * only wastes the round trip — but everything downstream of the failure
     * (copy, Crashlytics, retry policy) must treat this as "not ready yet",
     * never as "this device is broken".
     */
    data object InFlight : AppCheckTokenResult

    /**
     * @param detail low-level diagnostic (SDK error code, exception type) kept
     *   out of user-facing copy and used for logs and Crashlytics only.
     */
    data class Failure(
        val reason: AppCheckFailureReason,
        val detail: String,
        /**
         * Whether the provider may try again within the same budget. Follows
         * the reason, except where the detail knows better: a response the SDK
         * could not parse is [AppCheckFailureReason.UNKNOWN] and yet certain
         * to fail again, because the SDK is already backing off from it.
         */
        val retryable: Boolean = reason.isTransient,
        /**
         * The platform error, kept only when the platform can offer the user a
         * fix for it: on Android, a Play Integrity error that `isRemediable()`.
         * Travels to the screen on `AppCheckUnavailableException.cause`.
         */
        val remediableCause: Throwable? = null,
    ) : AppCheckTokenResult
}
