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
    fun anUnreachableAttestationEndpointIsNotReported() {
        // The regression this guards: twenty-one reports under one issue on
        // 1.8.23, every one a device that had just lost its network — a VPN
        // tunnel dropping, a radio reconnecting on resume — with DNS failing
        // for api.rusthub.me and Google's ad hosts in the same breadcrumbs.
        // Attestation is the first hop, so it was the thing that got filed.
        assertFalse(
            AppCheckUnavailableException(
                reason = AppCheckFailureReason.ATTESTATION_UNREACHABLE,
                message = "App Check token unavailable (attestation_unreachable): " +
                    "io:UnknownHostException",
            ).isWorthReporting()
        )
    }

    @Test
    fun everyOtherAppCheckReasonIsStillReported() {
        val reasons = AppCheckFailureReason.entries.filter {
            it != AppCheckFailureReason.PREPARING &&
                it != AppCheckFailureReason.ATTESTATION_UNREACHABLE
        }

        for (reason in reasons) {
            assertTrue(
                AppCheckUnavailableException(reason, "unavailable").isWorthReporting(),
                "$reason should still be reported",
            )
        }
    }

    @Test
    fun theSdksOwnBackoffIsNotReported() {
        // The regression this guards: one device got a 403 verdict at 12:54:07
        // and two "Too many attempts" at 12:54:09, filed as three non-fatals
        // under two issues for one fact the first report already carried.
        assertFalse(
            AppCheckUnavailableException(
                reason = AppCheckFailureReason.RATE_LIMITED,
                message = "App Check token unavailable (rate_limited): " +
                    "firebase:Too many attempts.",
                detail = "firebase:Too many attempts.",
            ).isWorthReporting()
        )
    }

    @Test
    fun playIntegrityThrottlingIsStillReported() {
        // Play Integrity throttling the app is the app minting too often,
        // which is a defect worth seeing; only the SDK's echo of an earlier
        // failure is filtered.
        assertTrue(
            AppCheckUnavailableException(
                reason = AppCheckFailureReason.RATE_LIMITED,
                message = "App Check token unavailable (rate_limited): integrity:-8",
                detail = "integrity:-8",
            ).isWorthReporting()
        )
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
