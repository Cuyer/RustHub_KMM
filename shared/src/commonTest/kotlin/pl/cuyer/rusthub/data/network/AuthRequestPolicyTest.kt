package pl.cuyer.rusthub.data.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthRequestPolicyTest {
    @Test
    fun fcmInstallationEndpointRequiresBearerToken() {
        assertTrue(shouldSendBearerToken("/fcm/installation"))
        assertTrue(shouldSendBearerToken("fcm/installation"))
    }

    @Test
    fun publicAuthEndpointsDoNotSendBearerToken() {
        assertFalse(shouldSendBearerToken("/auth/google"))
        // Sign in with Apple authenticates by body like the others; a guest's
        // bearer used to ride along and count against the guest's rate bucket.
        assertFalse(shouldSendBearerToken("/auth/apple"))
        assertFalse(shouldSendBearerToken("/auth/refresh"))
        assertFalse(shouldSendBearerToken("/auth/restore/authentication/options"))
        assertFalse(shouldSendBearerToken("/auth/restore/authentication/verify"))
    }

    @Test
    fun authenticatedAuthEndpointsStillSendBearerToken() {
        assertTrue(shouldSendBearerToken("/auth/upgrade"))
        assertTrue(shouldSendBearerToken("/auth/logout"))
        assertTrue(shouldSendBearerToken("/auth/restore/registration/options"))
        assertTrue(shouldSendBearerToken("/auth/restore/registration/verify"))
    }
}
