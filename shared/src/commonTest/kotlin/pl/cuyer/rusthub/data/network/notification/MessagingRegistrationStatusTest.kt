package pl.cuyer.rusthub.data.network.notification

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessagingRegistrationStatusTest {
    @Test
    fun successStatusesAreRegistrationSuccess() {
        assertTrue(isMessagingRegistrationSuccessful(200))
        assertTrue(isMessagingRegistrationSuccessful(204))
    }

    @Test
    fun unauthorizedAndServerErrorsAreRegistrationFailures() {
        assertFalse(isMessagingRegistrationSuccessful(401))
        assertFalse(isMessagingRegistrationSuccessful(500))
    }
}
