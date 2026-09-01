package pl.cuyer.rusthub.data.network.auth.model

import pl.cuyer.rusthub.domain.model.AccountDurability
import kotlin.time.Instant

/**
 * `UNKNOWN` covers both a server that predates the field and one that was rolled
 * back, because the DTO default is UNKNOWN and `coerceInputValues` maps unrecognised
 * constants onto it too. Rendering nothing in that case is the point: the previous
 * behaviour inferred an answer from the token's `exp` and was wrong about it.
 */
fun AccountDurabilityDto.toDomain(): AccountDurability = when (this) {
    AccountDurabilityDto.UNKNOWN -> AccountDurability.Unknown
    AccountDurabilityDto.EXPIRING -> AccountDurability.Expiring
    AccountDurabilityDto.PERMANENT -> AccountDurability.Permanent
}

/**
 * Parsed defensively: a malformed timestamp degrades to "no date" rather than
 * failing the whole auth response it arrived on.
 */
fun String?.toExpiryInstant(): Instant? =
    this?.let { runCatching { Instant.parse(it) }.getOrNull() }
