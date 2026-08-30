package pl.cuyer.rusthub.util

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashReportingTest {

    @Test
    fun aStillRunningMintIsNotReported() {
        // The regression this guards: PREPARING is the documented normal
        // outcome of a cold Play Integrity mint, and every occurrence was
        // filed as a non-fatal — six in one night, all of them "working as
        // designed".
        assertFalse(
            AppCheckUnavailableException(
                reason = AppCheckFailureReason.PREPARING,
                message = "App Check token unavailable (preparing): fetch_in_flight",
            ).isWorthReporting()
        )
    }

    @Test
    fun everyOtherAppCheckReasonIsStillReported() {
        val reasons = AppCheckFailureReason.entries.filter {
            it != AppCheckFailureReason.PREPARING
        }

        for (reason in reasons) {
            assertTrue(
                AppCheckUnavailableException(reason, "unavailable").isWorthReporting(),
                "$reason should still be reported",
            )
        }
    }

    @Test
    fun transportTimeoutsAreNotReported() {
        assertFalse(SocketTimeoutException("socket").isWorthReporting())
        assertFalse(ConnectTimeoutException("connect").isWorthReporting())
        assertFalse(HttpRequestTimeoutException("https://api.rusthub.me", 15_000L).isWorthReporting())
        // The same failure after ApiExceptionMapper has folded it into the
        // domain type: filtered in one path and reported in the other would be
        // worse than not filtering at all.
        assertFalse(TimeoutException("Connection timed out").isWorthReporting())
    }

    @Test
    fun connectivityFailuresAreStillReported() {
        // Deliberately not filtered: ApiExceptionMapper produces this for every
        // IOException, and an SSL or protocol failure arrives looking exactly
        // like a user walking into a lift.
        assertTrue(NetworkUnavailableException("no network").isWorthReporting())
        assertTrue(IllegalStateException("boom").isWorthReporting())
    }
}
