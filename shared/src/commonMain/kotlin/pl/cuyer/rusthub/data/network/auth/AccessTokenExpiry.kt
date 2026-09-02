package pl.cuyer.rusthub.data.network.auth

import kotlin.io.encoding.Base64
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * How close to its `exp` an access token stops being sent as-is and is
 * refreshed first instead.
 *
 * Wide enough to absorb the round trip plus a modest device-clock error in the
 * "ahead" direction; a clock that is *behind* by more than this still sends an
 * expired token and falls back to the reactive 401 path, which is exactly what
 * happened on every request before proactive refresh existed.
 */
internal val ACCESS_TOKEN_REFRESH_SKEW: Duration = 30.seconds

/**
 * The `exp` claim of a JWT access token, or null when the value is not a JWT
 * with a numeric `exp`.
 *
 * Deliberately no signature check: only the server verifies tokens. The client
 * reads the claim for one decision - whether a refresh is due *before* a
 * request goes out - and a wrong answer costs nothing but a 401 round trip,
 * which is the behaviour the reactive path already handles.
 */
internal fun accessTokenExpiresAt(accessToken: String): Instant? {
    val segments = accessToken.split('.')
    if (segments.size != 3) return null
    val payload = runCatching { decodeBase64UrlSegment(segments[1]) }.getOrNull() ?: return null
    val exp = runCatching {
        Json.parseToJsonElement(payload).jsonObject["exp"]?.jsonPrimitive?.longOrNull
    }.getOrNull() ?: return null
    return Instant.fromEpochSeconds(exp)
}

/**
 * True when a token with this expiry should be refreshed rather than sent.
 * An undecodable expiry is never stale: the reactive 401 path remains the
 * authority for tokens this code cannot read.
 */
internal fun isAccessTokenStale(
    expiresAt: Instant?,
    now: Instant,
    skew: Duration = ACCESS_TOKEN_REFRESH_SKEW,
): Boolean = expiresAt != null && expiresAt <= now + skew

private fun decodeBase64UrlSegment(segment: String): String {
    // JWT segments drop the padding; the decoder wants it back.
    val padded = segment + "=".repeat((4 - segment.length % 4) % 4)
    return Base64.UrlSafe.decode(padded).decodeToString()
}
