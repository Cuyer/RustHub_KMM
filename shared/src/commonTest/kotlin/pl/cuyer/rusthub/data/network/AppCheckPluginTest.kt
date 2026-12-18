package pl.cuyer.rusthub.data.network

import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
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
        val result = appCheckFailureFor(null, waitedMillis = 60_612L)

        assertEquals(AppCheckFailureReason.TIMEOUT, result.reason)
        assertEquals("backstopMs=60500", result.detail)
    }

    @Test
    fun backstopFiringLongAfterItWasDueIsASuspendedWaitNotATimeout() {
        // The defect this guards: a request waiting for a token when the
        // process was frozen in the background came back six minutes later,
        // measured 382 974 ms against what was then an 8 500 ms backstop, and was filed as a
        // timeout. A hung provider cannot make a timer fire late; only a
        // process that was not running can, and nobody was waiting on it.
        val result = appCheckFailureFor(null, waitedMillis = 382_974L)

        assertEquals(AppCheckFailureReason.PREPARING, result.reason)
        assertEquals("backstop_suspended lateByMs=322474", result.detail)
    }

    @Test
    fun aBackstopMerelyDelayedByASlowDispatcherIsStillATimeout() {
        // The slack exists for scheduler jitter, not for suspensions shorter
        // than it: anything under five seconds late is read as on time.
        val result = appCheckFailureFor(null, waitedMillis = 60_500L + 4_999L)

        assertEquals(AppCheckFailureReason.TIMEOUT, result.reason)
    }

    @Test
    fun remediableFailureKeepsItsCauseOnTheException() {
        // Play's fix-it dialog needs the very exception Play Integrity threw;
        // the sign-in screens only ever see the exception the plugin builds.
        val playError = IllegalStateException("play")

        val exception = appCheckUnavailable(
            AppCheckTokenResult.Failure(
                reason = AppCheckFailureReason.PLAY_SERVICES_MISSING,
                detail = "integrity:-6:remediable",
                remediableCause = playError,
            )
        )

        assertTrue(exception.isRemediable)
        assertSame(playError, exception.cause)
        assertEquals(AppCheckFailureReason.PLAY_SERVICES_MISSING, exception.reason)
        assertEquals("integrity:-6:remediable", exception.detail)
    }

    @Test
    fun failureWithoutRemediableCauseIsNotRemediable() {
        val exception = appCheckUnavailable(
            AppCheckTokenResult.Failure(
                reason = AppCheckFailureReason.APP_INSTALL_UNVERIFIED,
                detail = "firebase:App attestation failed",
            )
        )

        assertFalse(exception.isRemediable)
        assertNull(exception.cause)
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

    // The backend (thedome AttestedRoutesTest) verifies App Check only where a session is
    // created or email is sent. These are its ten paths, exactly.
    private val attested = listOf(
        "/auth/register",
        "/auth/anonymous",
        "/auth/login",
        "/auth/google",
        "/auth/apple",
        "/auth/vk",
        "/auth/email-exists",
        "/auth/forgot-password",
        "/auth/restore/authentication/options",
        "/auth/restore/authentication/verify",
    )

    @Test
    fun requiresAppCheckTokenTrueForEachAttestedPath() {
        attested.forEach { path ->
            assertTrue(requiresAppCheckToken(path), "$path must attest")
            // Callers hand over whatever the URL builder gives them, which is not
            // guaranteed to carry a leading slash.
            assertTrue(requiresAppCheckToken(path.removePrefix("/")), "$path unrooted must attest")
        }
    }

    @Test
    fun falseForServersItemsRefreshFcmBillingConfig() {
        // Routine reads and session upkeep rest on the JWT and the rate limiters. Asking
        // for a token here made every request pay for a Play Integrity mint, and a device
        // on a flaky network got error screens on reads that needed no attestation.
        listOf(
            "/servers",
            "/console/servers",
            "/items",
            "/monuments",
            "/auth/refresh",
            "/auth/upgrade",
            "/auth/logout",
            "/auth/restore/registration/options",
            "/fcm/installation",
            "/billing/purchase",
            "/config",
            "/config/limits",
            "/me",
            "/auth/anonymous/extra",
        ).forEach { path ->
            assertFalse(requiresAppCheckToken(path), "$path must not attest")
        }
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
