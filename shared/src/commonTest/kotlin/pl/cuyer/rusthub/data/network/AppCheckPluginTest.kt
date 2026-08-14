package pl.cuyer.rusthub.data.network

import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppCheckPluginTest {

    @Test
    fun providerFailureReasonSurvivesToTheRequestFailure() {
        // The regression this guards: a device that cannot reach Google used to
        // be reported as a plain connection problem, so the user was told to
        // check a connection that was working.
        val result = appCheckFailureFor(
            AppCheckTokenResult.Failure(
                reason = AppCheckFailureReason.ATTESTATION_UNREACHABLE,
                detail = "io:UnknownHostException",
            )
        )

        assertEquals(AppCheckFailureReason.ATTESTATION_UNREACHABLE, result.reason)
        assertEquals("io:UnknownHostException", result.detail)
    }

    @Test
    fun abandonedTokenWaitIsReportedAsTimeout() {
        val result = appCheckFailureFor(null)

        assertEquals(AppCheckFailureReason.TIMEOUT, result.reason)
    }

    @Test
    fun blankTokenIsNotMistakenForADeviceProblem() {
        val result = appCheckFailureFor(AppCheckTokenResult.Success(""))

        assertEquals(AppCheckFailureReason.UNKNOWN, result.reason)
        assertEquals("blank_token", result.detail)
    }

    @Test
    fun onlyReasonsThatCanChangeOnRetryAreTransient() {
        // Retrying a missing Play Store just delays the message the user needs,
        // and each retry is charged against the plugin's token budget.
        val transient = AppCheckFailureReason.entries.filter { it.isTransient }

        assertEquals(
            listOf(
                AppCheckFailureReason.ATTESTATION_UNREACHABLE,
                AppCheckFailureReason.UNKNOWN,
            ),
            transient,
        )
        assertFalse(AppCheckFailureReason.PLAY_STORE_MISSING.isTransient)
        assertFalse(AppCheckFailureReason.APP_INSTALL_UNVERIFIED.isTransient)
        assertFalse(AppCheckFailureReason.RATE_LIMITED.isTransient)
        assertTrue(AppCheckFailureReason.ATTESTATION_UNREACHABLE.isTransient)
    }
}
