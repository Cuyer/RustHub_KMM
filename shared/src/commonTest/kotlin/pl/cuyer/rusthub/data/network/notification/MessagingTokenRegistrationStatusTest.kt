package pl.cuyer.rusthub.data.network.notification

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessagingTokenRegistrationStatusTest {
    @Test
    fun successStatusesAreRegistrationSuccess() {
        assertTrue(isMessagingTokenRegistrationSuccessful(200))
        assertTrue(isMessagingTokenRegistrationSuccessful(204))
    }

    @Test
    fun unauthorizedAndServerErrorsAreRegistrationFailures() {
        assertFalse(isMessagingTokenRegistrationSuccessful(401))
        assertFalse(isMessagingTokenRegistrationSuccessful(500))
    }
}
