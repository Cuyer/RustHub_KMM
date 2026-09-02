package pl.cuyer.rusthub.data.network

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult

class AppCheckRefreshCoordinatorTest {

    private var clock = Instant.fromEpochSeconds(1_000_000)

    @Test
    fun onlyAForbiddenOnARequestThatCarriedATokenIsARejection() {
        assertTrue(isAppCheckRejection(403, "t1"))
        // Bypass builds carry no App Check token: a 403 cannot be about one.
        assertFalse(isAppCheckRejection(403, null))
        assertFalse(isAppCheckRejection(403, ""))
        // 401 belongs to the bearer path; everything else is not an attestation verdict.
        for (status in listOf(200, 401, 409, 429, 500, 503)) {
            assertFalse(isAppCheckRejection(status, "t1"), "status $status")
        }
    }

    @Test
    fun onlyAForbiddenWithATokenIsResentAndOnlyOnce() {
        assertTrue(shouldResendWithFreshAppCheckToken(403, "t1", alreadyResent = false))
        assertFalse(shouldResendWithFreshAppCheckToken(403, "t1", alreadyResent = true))
        // Bypass builds carry no App Check token: nothing to replace.
        assertFalse(shouldResendWithFreshAppCheckToken(403, null, alreadyResent = false))
        assertFalse(shouldResendWithFreshAppCheckToken(403, "", alreadyResent = false))
        // 401 belongs to the bearer path; everything else is not an attestation verdict.
        for (status in listOf(200, 401, 409, 429, 500, 503)) {
            assertFalse(shouldResendWithFreshAppCheckToken(status, "t1", alreadyResent = false), "status $status")
        }
    }

    @Test
    fun rejectedTokenStillCachedIsReplacedByOneForcedMint() = runBlocking {
        val sdk = FakeAppCheck(cached = success("t1"), forced = success("t2"))
        val coordinator = coordinator(sdk)

        assertEquals("t2", coordinator.replacementFor("t1"))
        assertEquals(listOf(false, true), sdk.calls)
    }

    @Test
    fun newerCachedTokenIsUsedWithoutAForcedMint() = runBlocking {
        // The SDK rotated on its own while the request was in flight.
        val sdk = FakeAppCheck(cached = success("t2"), forced = success("t3"))
        val coordinator = coordinator(sdk)

        assertEquals("t2", coordinator.replacementFor("t1"))
        assertEquals(listOf(false), sdk.calls)
    }

    @Test
    fun concurrentRejectionsOfOneTokenShareOneMint() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val sdk = FakeAppCheck(cached = success("t1"), forced = success("t2"), forcedGate = gate)
        val coordinator = coordinator(sdk)
        val results = mutableListOf<String?>()

        val jobs = List(4) { launch { results += coordinator.replacementFor("t1") } }
        repeat(10) { yield() }
        gate.complete(Unit)
        jobs.forEach { it.join() }

        assertEquals(4, results.size)
        assertTrue(results.all { it == "t2" })
        assertEquals(1, sdk.calls.count { it })
        assertEquals(1, sdk.calls.count { !it })
    }

    @Test
    fun forcedMintsAreRateLimitedAcrossRejections() = runBlocking {
        val sdk = FakeAppCheck(cached = success("t1"), forced = failure())
        val coordinator = coordinator(sdk)

        assertNull(coordinator.replacementFor("t1"))
        assertEquals(1, sdk.calls.count { it })

        // A second rejection inside the window reads the cache but does not mint.
        assertNull(coordinator.replacementFor("t1"))
        assertEquals(1, sdk.calls.count { it })

        clock += FORCED_MINT_COOLDOWN + 1.seconds
        sdk.forced = success("t3")
        assertEquals("t3", coordinator.replacementFor("t1"))
        assertEquals(2, sdk.calls.count { it })
    }

    @Test
    fun aMintThatReturnsTheRejectedTokenIsNoReplacement() = runBlocking {
        val sdk = FakeAppCheck(cached = success("t1"), forced = success("t1"))
        val coordinator = coordinator(sdk)

        assertNull(coordinator.replacementFor("t1"))
    }

    @Test
    fun inFlightAndFailedMintsYieldNoReplacement() = runBlocking {
        val sdk = FakeAppCheck(cached = AppCheckTokenResult.InFlight, forced = AppCheckTokenResult.InFlight)
        val coordinator = coordinator(sdk)

        assertNull(coordinator.replacementFor("t1"))
        assertEquals(listOf(false, true), sdk.calls)
    }

    private fun coordinator(sdk: FakeAppCheck) = AppCheckRefreshCoordinator(
        fetch = sdk::fetch,
        now = { clock },
    )

    private fun success(token: String) = AppCheckTokenResult.Success(token)

    private fun failure() = AppCheckTokenResult.Failure(
        reason = AppCheckFailureReason.RATE_LIMITED,
        detail = "test",
    )

    private class FakeAppCheck(
        var cached: AppCheckTokenResult,
        var forced: AppCheckTokenResult,
        private val forcedGate: CompletableDeferred<Unit>? = null,
    ) {
        val calls = mutableListOf<Boolean>()

        suspend fun fetch(forceRefresh: Boolean): AppCheckTokenResult {
            calls += forceRefresh
            if (forceRefresh) forcedGate?.await()
            return if (forceRefresh) forced else cached
        }
    }
}
