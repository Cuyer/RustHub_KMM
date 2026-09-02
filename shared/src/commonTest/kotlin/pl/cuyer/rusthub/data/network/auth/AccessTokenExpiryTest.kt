package pl.cuyer.rusthub.data.network.auth

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class AccessTokenExpiryTest {

    @Test
    fun readsExpFromAnUnpaddedJwtPayload() {
        // Real tokens from the backend: base64url without padding, exp in seconds.
        val token = jwt("""{"username":"anon-1","exp":1735689600}""")

        assertEquals(Instant.fromEpochSeconds(1735689600), accessTokenExpiresAt(token))
    }

    @Test
    fun payloadWhosePaddedLengthDiffersStillDecodes() {
        // Different payload lengths exercise every padding remainder (0, 2, 3).
        for (name in listOf("a", "ab", "abc", "abcd", "abcde")) {
            val token = jwt("""{"username":"$name","exp":1700000000}""")
            assertEquals(
                Instant.fromEpochSeconds(1700000000),
                accessTokenExpiresAt(token),
                "payload for $name",
            )
        }
    }

    @Test
    fun anythingThatIsNotAJwtHasNoExpiry() {
        assertNull(accessTokenExpiresAt(""))
        assertNull(accessTokenExpiresAt("opaque-token"))
        assertNull(accessTokenExpiresAt("a.b"))
        assertNull(accessTokenExpiresAt("a.!!!.c"))
        assertNull(accessTokenExpiresAt(jwt("not json")))
        assertNull(accessTokenExpiresAt(jwt("""{"username":"u"}""")))
        assertNull(accessTokenExpiresAt(jwt("""{"exp":"soon"}""")))
    }

    @Test
    fun expiredAndAboutToExpireTokensAreStale() {
        val now = Instant.fromEpochSeconds(1_000_000)

        assertTrue(isAccessTokenStale(now - 1.seconds, now))
        assertTrue(isAccessTokenStale(now, now))
        assertTrue(isAccessTokenStale(now + ACCESS_TOKEN_REFRESH_SKEW, now))
    }

    @Test
    fun tokensWithTimeLeftBeyondTheSkewAreFresh() {
        val now = Instant.fromEpochSeconds(1_000_000)

        assertFalse(isAccessTokenStale(now + ACCESS_TOKEN_REFRESH_SKEW + 1.seconds, now))
        assertFalse(isAccessTokenStale(now + 3600.seconds, now))
    }

    @Test
    fun unreadableExpiryIsNeverStale() {
        // The reactive 401 path stays the authority for tokens this code
        // cannot decode; guessing "stale" would refresh on every request.
        assertFalse(isAccessTokenStale(null, Instant.fromEpochSeconds(1_000_000)))
    }

    private fun jwt(payloadJson: String): String {
        val header = base64Url("""{"alg":"HS256","typ":"JWT"}""")
        return "$header.${base64Url(payloadJson)}.signature"
    }

    private fun base64Url(text: String): String =
        Base64.UrlSafe.encode(text.encodeToByteArray()).trimEnd('=')
}
