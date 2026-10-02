package pl.cuyer.rusthub.data

import pl.cuyer.rusthub.data.network.auth.model.AccountDurabilityDto
import pl.cuyer.rusthub.data.network.auth.model.toDomain
import pl.cuyer.rusthub.data.network.auth.model.toExpiryInstant
import database.UserEntity
import pl.cuyer.rusthub.data.local.mapper.toUser
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/**
 * Guards the three-state encoding end to end. The bug this replaces came from
 * inferring durability rather than carrying it, so every place it is re-encoded -
 * wire enum, SQLite column - has to preserve "unknown" as its own value rather than
 * folding it into "expiring".
 */
class AccountDurabilityMappingTest {

    private val tokens = SecureTokens(
        accessToken = "access",
        refreshToken = "refresh",
        obfuscatedId = "obf",
    )

    private fun entity(durable: Long?, expiresAt: String? = null) = UserEntity(
        id = "default",
        email = null,
        username = "anon-1",
        provider = "ANONYMOUS",
        subscribed = 0L,
        email_confirmed = 0L,
        anon_durable = durable,
        anon_expires_at = expiresAt,
    )

    @Test
    fun `a null durability column round-trips as Unknown and never as Expiring`() {
        // The load-bearing case: a row written before this field existed must not be
        // rendered as an account that is about to be deleted.
        assertEquals(AccountDurability.Unknown, entity(durable = null).toUser(tokens).accountDurability)
    }

    @Test
    fun `zero is Expiring and one is Permanent`() {
        assertEquals(AccountDurability.Expiring, entity(durable = 0L).toUser(tokens).accountDurability)
        assertEquals(AccountDurability.Permanent, entity(durable = 1L).toUser(tokens).accountDurability)
    }

    @Test
    fun `a stored expiry parses back and a malformed one degrades to null`() {
        val stored = "2026-09-08T12:00:00Z"
        assertEquals(
            Instant.parse(stored),
            entity(durable = 0L, expiresAt = stored).toUser(tokens).anonymousExpiresAt,
        )
        // Must not throw: a bad column value cannot be allowed to break loading the
        // session it belongs to.
        assertNull(entity(durable = 0L, expiresAt = "not-a-date").toUser(tokens).anonymousExpiresAt)
    }

    @Test
    fun `the wire enum maps one to one with UNKNOWN preserved`() {
        assertEquals(AccountDurability.Unknown, AccountDurabilityDto.UNKNOWN.toDomain())
        assertEquals(AccountDurability.Expiring, AccountDurabilityDto.EXPIRING.toDomain())
        assertEquals(AccountDurability.Permanent, AccountDurabilityDto.PERMANENT.toDomain())
    }

    @Test
    fun `a malformed wire timestamp degrades instead of failing the response`() {
        assertNull("garbage".toExpiryInstant())
        assertNull(null.toExpiryInstant())
        assertEquals(Instant.parse("2026-09-08T12:00:00Z"), "2026-09-08T12:00:00Z".toExpiryInstant())
    }
}
