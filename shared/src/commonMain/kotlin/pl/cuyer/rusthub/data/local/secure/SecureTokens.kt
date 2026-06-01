package pl.cuyer.rusthub.data.local.secure

import kotlinx.serialization.Serializable

/**
 * Pakiet danych poświadczeń przekazywany do/z [SecureTokenStorage]. Trzymany
 * razem, żeby jeden zapis do skarbca = jedna spójna operacja (brak okna, w
 * którym mamy access_token z nowej sesji i refresh_token ze starej).
 */
@Serializable
data class SecureTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val obfuscatedId: String? = null,
)
