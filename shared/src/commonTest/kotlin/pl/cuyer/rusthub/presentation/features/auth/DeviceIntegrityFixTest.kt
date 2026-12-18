package pl.cuyer.rusthub.presentation.features.auth

import kotlinx.coroutines.test.runTest
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.util.IntegrityRemediationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceIntegrityFixTest {

    private val remediable = AppCheckUnavailableException(
        reason = AppCheckFailureReason.PLAY_STORE_MISSING,
        message = "App Check token unavailable (play_store_missing)",
        detail = "integrity:-14:remediable",
        cause = IllegalStateException("play"),
        isRemediable = true,
    )

    private val notRemediable = AppCheckUnavailableException(
        reason = AppCheckFailureReason.APP_INSTALL_UNVERIFIED,
        message = "App Check token unavailable (app_install_unverified)",
        detail = "firebase:App attestation failed",
    )

    private class FakeRemediator(vararg results: IntegrityRemediationResult) {
        private val queue = ArrayDeque(results.toList())
        var calls = 0
            private set

        suspend fun remediate(error: AppCheckUnavailableException): IntegrityRemediationResult {
            calls++
            return queue.removeFirst()
        }
    }

    @Test
    fun remediableFailureFixedByPlayAsksForRetry() = runTest {
        val remediator = FakeRemediator(IntegrityRemediationResult.FIXED)
        val fix = DeviceIntegrityFix(remediator::remediate)

        assertTrue(fix.fix(remediable))
        assertEquals(1, remediator.calls)
    }

    @Test
    fun nonRemediableFailureNeverOpensTheDialog() = runTest {
        // Play's verdict on the install (sideload, root) has no client-side fix:
        // the dialog could only confuse, so the screen keeps today's error.
        val remediator = FakeRemediator()
        val fix = DeviceIntegrityFix(remediator::remediate)

        assertFalse(fix.fix(notRemediable))
        assertEquals(0, remediator.calls)
    }

    @Test
    fun cancelledOrUnavailableDialogFallsBackToTheError() = runTest {
        val remediator = FakeRemediator(
            IntegrityRemediationResult.CANCELLED,
            IntegrityRemediationResult.UNAVAILABLE,
        )
        val fix = DeviceIntegrityFix(remediator::remediate)

        assertFalse(fix.fix(remediable))
        assertFalse(fix.fix(remediable))
        assertEquals(2, remediator.calls)
    }

    @Test
    fun failureOfTheRetryAfterAFixDoesNotOpenASecondDialog() = runTest {
        // Play said "fixed" and the automatic retry failed the same way: a
        // second dialog would start a loop. The user gets the error and Retry,
        // and their own Retry may open the dialog again.
        val remediator = FakeRemediator(
            IntegrityRemediationResult.FIXED,
            IntegrityRemediationResult.CANCELLED,
        )
        val fix = DeviceIntegrityFix(remediator::remediate)

        assertTrue(fix.fix(remediable))
        assertFalse(fix.fix(remediable))
        assertEquals(1, remediator.calls)

        assertFalse(fix.fix(remediable))
        assertEquals(2, remediator.calls)
    }

    @Test
    fun anyFailureOfTheRetryUsesUpTheMark() = runTest {
        // The retry failed for another reason, then the user retried by hand
        // and hit a remediable error: that one is a fresh attempt and gets
        // the dialog.
        val remediator = FakeRemediator(
            IntegrityRemediationResult.FIXED,
            IntegrityRemediationResult.FIXED,
        )
        val fix = DeviceIntegrityFix(remediator::remediate)

        assertTrue(fix.fix(remediable))
        assertFalse(fix.fix(notRemediable))
        assertTrue(fix.fix(remediable))
        assertEquals(2, remediator.calls)
    }
}
