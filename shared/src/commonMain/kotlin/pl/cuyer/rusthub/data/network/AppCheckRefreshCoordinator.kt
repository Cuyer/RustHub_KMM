package pl.cuyer.rusthub.data.network

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Least time between two forced App Check mints, whatever the traffic.
 *
 * A forced mint is three sequential round trips to Play Integrity (or App
 * Attest), and Play throttles them per device ("Too many attempts"). A backend
 * that keeps rejecting tokens must therefore cost one mint per window, not one
 * per failed request.
 */
internal val FORCED_MINT_COOLDOWN: Duration = 30.seconds

/**
 * Whether a response is the backend refusing the App Check token this request
 * carried.
 *
 * The backend answers 403 for exactly two things - a failed attestation and a
 * failed origin check - and never for the account, which gets 401. A request
 * that carried no token (bypass builds) cannot have had one refused.
 */
internal fun isAppCheckRejection(statusCode: Int, sentToken: String?): Boolean =
    statusCode == 403 && !sentToken.isNullOrBlank()

/**
 * Whether a refusal is worth one resend with a freshly minted token. Both 403
 * sources fire in the Plugins phase, before routing, so the handler never ran
 * and a resend is side-effect free for any method; a resend is never resent.
 */
internal fun shouldResendWithFreshAppCheckToken(
    statusCode: Int,
    sentToken: String?,
    alreadyResent: Boolean,
): Boolean = isAppCheckRejection(statusCode, sentToken) && !alreadyResent

/**
 * Single-flight replacement of a rejected App Check token - what Firebase
 * recommends a client do when its backend rejects a token: refresh and retry
 * once. Never sign the user out over it; the token says nothing about them.
 *
 * Every request that failed with the same token wants the same thing, one new
 * token, so the first caller mints under the mutex and later callers reuse it.
 * A cached read comes first because the SDK may already hold something newer
 * (its own rotation, or a mint another rejection triggered), and a cached read
 * is free where a forced mint is not. Forced mints are further rate limited by
 * [FORCED_MINT_COOLDOWN].
 */
internal class AppCheckRefreshCoordinator(
    private val fetch: suspend (forceRefresh: Boolean) -> AppCheckTokenResult,
    private val now: () -> Instant = { Clock.System.now() },
    private val forcedMintCooldown: Duration = FORCED_MINT_COOLDOWN,
) {
    private val mutex = Mutex()
    private var lastRejected: String? = null
    private var lastReplacement: String? = null
    private var lastForcedMintAt: Instant? = null

    /** A token to resend with, or null when nothing newer could be obtained. */
    suspend fun replacementFor(rejectedToken: String): String? = mutex.withLock {
        val known = lastReplacement
        if (rejectedToken == lastRejected && known != null) return@withLock known

        val cached = fetch(false).usableTokenOtherThan(rejectedToken)
        if (cached != null) return@withLock remember(rejectedToken, cached)

        val forcedAt = lastForcedMintAt
        if (forcedAt != null && now() - forcedAt < forcedMintCooldown) {
            return@withLock remember(rejectedToken, null)
        }
        lastForcedMintAt = now()
        remember(rejectedToken, fetch(true).usableTokenOtherThan(rejectedToken))
    }

    private fun remember(rejected: String, replacement: String?): String? {
        lastRejected = rejected
        lastReplacement = replacement
        return replacement
    }

    private fun AppCheckTokenResult.usableTokenOtherThan(rejected: String): String? =
        (this as? AppCheckTokenResult.Success)
            ?.token
            ?.takeIf { it.isNotBlank() && it != rejected }
}
