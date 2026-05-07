package pl.cuyer.rusthub.data.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AuthRequestPolicyTest {
    @Test
    fun fcmTokenEndpointRequiresBearerToken() {
        assertTrue(shouldSendBearerToken("/fcm/token"))
        assertTrue(shouldSendBearerToken("fcm/token"))
    }

    @Test
    fun publicAuthEndpointsDoNotSendBearerToken() {
        assertFalse(shouldSendBearerToken("/auth/google"))
    }
}
