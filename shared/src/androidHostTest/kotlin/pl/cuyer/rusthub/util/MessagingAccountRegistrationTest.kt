package pl.cuyer.rusthub.util

import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository
import kotlin.test.*

class MessagingAccountRegistrationTest {
    @Test fun sameInstallationRegistersAgainWhenTheAccountChanges() = runBlocking {
        var user: User? = User("mail", "first", "jwt", "refresh", "one", AuthProvider.LOCAL,
            subscribed = true, emailConfirmed = true)
        val auth = mockk<AuthDataSource>()
        coEvery { auth.getUserOnce() } answers { user }
        val repository = mockk<MessagingRegistrationRepository>()
        coEvery { repository.registerInstallation(any()) } returns true
        val scheduler = mockk<MessagingTokenScheduler>(relaxed = true)
        val registration = MessagingRegistrationManager(repository, scheduler, auth)
        assertTrue(registration.registerInstallation("same-fid"))
        assertTrue(registration.registerInstallation("same-fid"))
        coVerify(exactly = 1) { repository.registerInstallation("same-fid") }
        user = user!!.copy(username = "second", obfuscatedId = "two")
        assertTrue(registration.registerInstallation("same-fid"))
        coVerify(exactly = 2) { repository.registerInstallation("same-fid") }
        user = null
        assertFalse(registration.registerInstallation("same-fid"))
        coVerify(exactly = 2) { repository.registerInstallation("same-fid") }
    }
}
