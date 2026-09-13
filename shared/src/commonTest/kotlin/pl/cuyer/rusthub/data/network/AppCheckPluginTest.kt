package pl.cuyer.rusthub.data.network

import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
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
            ),
            waitedMillis = 3_100L,
        )

        assertEquals(AppCheckFailureReason.ATTESTATION_UNREACHABLE, result.reason)
        assertEquals("io:UnknownHostException", result.detail)
    }

    @Test
    fun aStillRunningMintIsNotReportedAsATimeout() {
        // The defect this guards: a budget that expired while attestation was
        // still running was recorded as a failure. Abandoning the wait cancels
        // our coroutine and nothing else — the SDK keeps minting and caches the
        // result — so the next request usually resolves App Check in ~0 ms.
        // Calling that a timeout put a device-problem message in front of a
        // user whose device was fine.
        val result = appCheckFailureFor(AppCheckTokenResult.InFlight, waitedMillis = 8_003L)

        assertEquals(AppCheckFailureReason.PREPARING, result.reason)
        assertNotEquals(AppCheckFailureReason.TIMEOUT, result.reason)
    }

    @Test
    fun backstopExpiryOnTimeIsStillReportedAsTimeout() {
        // Null now means only one thing: the provider failed to honour the
        // budget it was given and the pipeline's backstop fired — on schedule,
        // which is what a hung provider looks like.
        val result = appCheckFailureFor(null, waitedMillis = 8_612L)

        assertEquals(AppCheckFailureReason.TIMEOUT, result.reason)
        assertEquals("backstopMs=8500", result.detail)
    }

    @Test
    fun backstopFiringLongAfterItWasDueIsASuspendedWaitNotATimeout() {
        // The defect this guards: a request waiting for a token when the
        // process was frozen in the background came back six minutes later,
        // measured 382 974 ms against an 8 500 ms backstop, and was filed as a
        // timeout. A hung provider cannot make a timer fire late; only a
        // process that was not running can, and nobody was waiting on it.
        val result = appCheckFailureFor(null, waitedMillis = 382_974L)

        assertEquals(AppCheckFailureReason.PREPARING, result.reason)
        assertEquals("backstop_suspended lateByMs=374474", result.detail)
    }

    @Test
    fun aBackstopMerelyDelayedByASlowDispatcherIsStillATimeout() {
        // The slack exists for scheduler jitter, not for suspensions shorter
        // than it: anything under five seconds late is read as on time.
        val result = appCheckFailureFor(null, waitedMillis = 8_500L + 4_999L)

        assertEquals(AppCheckFailureReason.TIMEOUT, result.reason)
    }

    @Test
    fun blankTokenIsNotMistakenForADeviceProblem() {
        val result = appCheckFailureFor(AppCheckTokenResult.Success(""), waitedMillis = 12L)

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

    @Test
    fun preparingIsNotRetriedInsideTheProvider() {
        // It can only be produced by the budget being exhausted, so a retry has
        // nothing left to spend. Marking it transient would make the provider
        // loop on an empty budget.
        assertFalse(AppCheckFailureReason.PREPARING.isTransient)
    }

    @Test
    fun configLimitsIsAnsweredWithoutAToken() {
        // Onboarding asks for it before Play Integrity has necessarily minted
        // anything, and the backend stopped verifying it (thedome 388befac).
        // Asking for a token here bought a cold mint and then a failure on the
        // one screen where failing strands the user.
        assertFalse(requiresAppCheckToken("/config/limits"))
    }

    @Test
    fun everythingElseStillRequiresAToken() {
        // The exemption is one path, not a prefix and not a general loosening.
        // These are the paths the blocked session actually tried.
        listOf(
            "/auth/anonymous",
            "/auth/google",
            "/auth/email-exists",
            "/auth/refresh",
            "/config",
            "/config/limits/extra",
            "/me",
            "/fcm/installation",
        ).forEach { path ->
            assertTrue(requiresAppCheckToken(path), "$path must still attest")
        }
    }

    @Test
    fun theExemptionMatchesWhetherOrNotThePathIsRooted() {
        // Mirrors shouldSendBearerToken: callers hand over whatever the URL
        // builder gives them, which is not guaranteed to carry a leading slash.
        assertEquals(
            requiresAppCheckToken("/config/limits"),
            requiresAppCheckToken("config/limits"),
        )
    }

    @Test
    fun everyReasonKeepsAStableAnalyticsCode() {
        // Codes are spelled out rather than derived from `name` because R8
        // renames enum constants in exactly the builds these diagnostics have
        // to be readable in. A duplicate would silently merge two failure
        // populations in the analytics breakdown.
        val codes = AppCheckFailureReason.entries.map { it.code }

        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.none { it.isBlank() })
    }
}
