package pl.cuyer.rusthub.domain.repository.auth

import kotlin.time.Instant
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User

/** Session persistence only; safe to use before the foreground app graph exists. */
interface AuthSessionDataSource {
    suspend fun insertUser(
        email: String?,
        username: String,
        accessToken: String,
        refreshToken: String?,
        obfuscatedId: String?,
        provider: AuthProvider,
        subscribed: Boolean,
        emailConfirmed: Boolean,
        // No defaults, deliberately: the compiler then enumerates every call site,
        // and a caller that forgets to pass the server's answer is a build error
        // rather than a silent Unknown that renders as a blank account card.
        accountDurability: AccountDurability,
        anonymousExpiresAt: Instant?,
    )

    suspend fun getUserOnce(): User?
}
