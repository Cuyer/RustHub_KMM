package pl.cuyer.rusthub.presentation.features.startup

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StartupMessagingRecoveryTest {
    @Test
    fun authenticatedUserTriggersOneBestEffortRegistrationAttempt() = runBlocking {
        var attempts = 0

        val recovered = recoverMessagingRegistrationAfterStartup(authenticatedUser()) {
            attempts += 1
            true
        }

        assertTrue(recovered)
        assertEquals(1, attempts)
    }

    @Test
    fun missingUserSkipsRegistrationAttempt() = runBlocking {
        var attempts = 0

        val recovered = recoverMessagingRegistrationAfterStartup(null) {
            attempts += 1
            true
        }

        assertFalse(recovered)
        assertEquals(0, attempts)
    }

    private fun authenticatedUser(): User =
        User(
            email = "player@example.com",
            username = "player",
            accessToken = "access",
            refreshToken = "refresh",
            obfuscatedId = "obfuscated",
            provider = AuthProvider.GOOGLE,
            subscribed = false,
            emailConfirmed = true,
        )
}
