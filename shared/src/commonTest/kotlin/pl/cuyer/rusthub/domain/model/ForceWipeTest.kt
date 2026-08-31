@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The release is first Thursday 14:00 America/New_York, so its UTC instant
 * moves with US daylight saving. These pin both sides of that shift - a fixed
 * 19:00 UTC assumption passes the winter cases and fails every summer one.
 */
class ForceWipeTest {

    @Test
    fun releaseIsEighteenUtcDuringDaylightSaving() {
        // 2026-07-02 is the first Thursday of July; 14:00 EDT is 18:00 UTC.
        assertEquals(
            Instant.parse("2026-07-02T18:00:00Z"),
            ForceWipe.nextAfter(Instant.parse("2026-07-01T00:00:00Z")),
        )
    }

    @Test
    fun releaseIsNineteenUtcOutsideDaylightSaving() {
        // 2026-12-03 is the first Thursday of December; 14:00 EST is 19:00 UTC.
        assertEquals(
            Instant.parse("2026-12-03T19:00:00Z"),
            ForceWipe.nextAfter(Instant.parse("2026-12-01T00:00:00Z")),
        )
    }

    @Test
    fun wipeStaysNextUntilTheDaylightSavingReleaseHour() {
        assertEquals(
            Instant.parse("2026-07-02T18:00:00Z"),
            ForceWipe.nextAfter(Instant.parse("2026-07-02T17:59:00Z")),
        )
    }

    @Test
    fun wipeRollsToNextMonthOnceTheDaylightSavingReleaseHourPasses() {
        // The regression: 18:00-19:00 UTC on a summer wipe day is exactly the
        // window the old fixed-19:00 constant kept counting down through.
        listOf("2026-07-02T18:00:00Z", "2026-07-02T18:30:00Z").forEach { at ->
            assertEquals(
                Instant.parse("2026-08-06T18:00:00Z"),
                ForceWipe.nextAfter(Instant.parse(at)),
                "wipe should already be live at $at",
            )
        }
    }

    @Test
    fun rollsForwardAcrossTheYearBoundary() {
        assertEquals(
            Instant.parse("2027-01-07T19:00:00Z"),
            ForceWipe.nextAfter(Instant.parse("2026-12-03T19:00:00Z")),
        )
    }

    @Test
    fun timeUntilNextMatchesTheReleaseInstant() {
        val now = Instant.parse("2026-07-02T17:00:00Z")
        assertEquals(ForceWipe.nextAfter(now) - now, ForceWipe.timeUntilNext(now))
        assertTrue(ForceWipe.timeUntilNext(now).isPositive())
    }

    @Test
    fun previousIsTheReleaseThatStartedTheCurrentCycle() {
        // Mid-July: the cycle running is the one that began on 2 July.
        assertEquals(
            Instant.parse("2026-07-02T18:00:00Z"),
            ForceWipe.previousAtOrBefore(Instant.parse("2026-07-15T00:00:00Z")),
        )
    }

    @Test
    fun previousRollsBackAcrossTheYearBoundary() {
        // Early January, before that month's first Thursday: the live cycle is
        // still December's.
        assertEquals(
            Instant.parse("2026-12-03T19:00:00Z"),
            ForceWipe.previousAtOrBefore(Instant.parse("2027-01-02T00:00:00Z")),
        )
    }

    @Test
    fun previousIsInclusiveOfTheReleaseInstant() {
        val release = Instant.parse("2026-07-02T18:00:00Z")
        assertEquals(release, ForceWipe.previousAtOrBefore(release))
    }

    @Test
    fun cycleProgressRunsFromZeroAtTheWipeToOneAtTheNext() {
        val start = Instant.parse("2026-07-02T18:00:00Z")
        val end = ForceWipe.nextAfter(start)

        assertEquals(0f, ForceWipe.cycleProgress(start))
        assertTrue(
            ForceWipe.cycleProgress(end - 1.seconds) > 0.99f,
            "should be nearly complete a second before the next wipe",
        )

        // Halfway between the two releases, whatever their actual spacing - the
        // gap between first-Thursdays is 28 to 35 days, not a fixed month.
        val midpoint = start + (end - start) / 2
        val progress = ForceWipe.cycleProgress(midpoint)
        assertTrue(
            progress in 0.49f..0.51f,
            "expected ~0.5 at the cycle midpoint but was $progress",
        )
    }

    @Test
    fun cycleProgressStaysInRangeAcrossAWholeYear() {
        var at = Instant.parse("2026-01-01T00:00:00Z")
        val end = Instant.parse("2027-01-01T00:00:00Z")
        while (at < end) {
            val progress = ForceWipe.cycleProgress(at)
            assertTrue(progress in 0f..1f, "progress $progress out of range at $at")
            at += 6.hours
        }
    }
}
