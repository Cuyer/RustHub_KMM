package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The reporter is the only place the [isWorthReporting] policy can be enforced,
 * so it is the only place worth testing it. `CrashReporterTest` in commonTest
 * covers which throwables the policy rejects; this covers that the sink obeys
 * it, which is the part that was broken.
 *
 * iOS because it is the actual whose sink is injectable - the Android one talks
 * to `FirebaseCrashlytics.getInstance()` directly. The guard is the same two
 * lines in both.
 */
class CrashReporterFilterTest {

    @Test
    fun theReporterDropsWhatTheFilterRejects() {
        // The defect this guards: isWorthReporting was applied only by
        // recordIfWorthReporting, which nothing but catchAndLog routed through.
        // Around fifty direct calls to the reporter went straight past it, and
        // production non-fatals pulled on 2026-09-03 contained both of the
        // populations the filter names - App Check `preparing`, and socket
        // timeouts reported by MessagingRegistrationClientImpl.
        val recorded = mutableListOf<String>()
        CrashReporter.configure(
            log = {},
            recordException = { message, _ -> recorded += message },
            setUserId = {},
        )

        CrashReporter.recordException(
            AppCheckUnavailableException(AppCheckFailureReason.PREPARING, "fetch_in_flight")
        )
        CrashReporter.recordException(TimeoutException("Connection timed out"))
        CrashReporter.recordException(IllegalStateException("a real defect"))

        assertEquals(listOf("a real defect"), recorded)
    }
}
