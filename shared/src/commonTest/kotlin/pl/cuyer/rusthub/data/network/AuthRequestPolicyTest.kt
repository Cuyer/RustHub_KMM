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
    }
}
