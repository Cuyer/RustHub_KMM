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
     * Google's attestation endpoints could not be reached. This is the
     * fingerprint of a network that blocks Google rather than of a broken
     * connection: the rest of the app's own API traffic is fine.
     */
    ATTESTATION_UNREACHABLE("attestation_unreachable"),

    /** Device-level throttling; a later attempt will work, an immediate one won't. */
    RATE_LIMITED("rate_limited"),

    /** Server-side/project misconfiguration. Nothing the user can do. */
    CONFIGURATION("configuration"),

    /** The token wait exceeded its budget without resolving either way. */
    TIMEOUT("timeout"),

    /** Classified as nothing more specific. */
    UNKNOWN("unknown"),
    ;

    /**
     * Whether retrying inside the provider has any chance of a different
     * answer. A missing Play Store will still be missing in one second, so
     * retrying it only delays the error the user needs to see.
     */
    val isTransient: Boolean
        get() = this == ATTESTATION_UNREACHABLE || this == UNKNOWN
}

/** Outcome of an [pl.cuyer.rusthub.util.AppCheckTokenProvider] token request. */
sealed interface AppCheckTokenResult {
    data class Success(val token: String) : AppCheckTokenResult

    /**
     * @param detail low-level diagnostic (SDK error code, exception type) kept
     *   out of user-facing copy and used for logs and Crashlytics only.
     */
    data class Failure(
        val reason: AppCheckFailureReason,
        val detail: String,
    ) : AppCheckTokenResult
}
