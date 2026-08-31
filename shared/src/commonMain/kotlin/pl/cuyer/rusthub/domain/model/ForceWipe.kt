package pl.cuyer.rusthub.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.number
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Facepunch force-wipes Rust on the first Thursday of every month, when the
 * monthly update ships. Every server wipes, so it is the one date the whole
 * player base plans around.
 *
 * A fixed cadence rather than API data, so it is computed on-device and needs
 * no network call.
 */
@OptIn(ExperimentalTime::class)
object ForceWipe {

    /**
     * Facepunch ships the monthly update around 14:00 America/New_York.
     *
     * The zone matters: the UTC instant moves with US daylight saving - 18:00
     * UTC from roughly March to November, 19:00 UTC otherwise. Pinning it to a
     * fixed 19:00 UTC left the countdown an hour late for most of the year.
     * Mirrors `ForceWipe` in the backend, which computes the same rule.
     */
    private val RELEASE_ZONE = TimeZone.of("America/New_York")
    private const val RELEASE_HOUR_LOCAL = 14

    /**
     * The next force wipe strictly after [now].
     *
     * On force-wipe day the wipe stays "next" only until the release hour
     * passes; after that the answer rolls to the following month.
     */
    fun nextAfter(now: Instant = Clock.System.now()): Instant {
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val thisMonth = firstThursdayRelease(today.year, today.month.number)
        if (thisMonth > now) return thisMonth
        return if (today.month.number == DECEMBER) {
            firstThursdayRelease(today.year + 1, 1)
        } else {
            firstThursdayRelease(today.year, today.month.number + 1)
        }
    }

    /** Time remaining until the next force wipe; never negative. */
    fun timeUntilNext(now: Instant = Clock.System.now()): Duration =
        (nextAfter(now) - now).coerceAtLeast(Duration.ZERO)

    /**
     * The most recent force wipe at or before [now] — the start of the cycle
     * currently being played.
     */
    fun previousAtOrBefore(now: Instant = Clock.System.now()): Instant {
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val thisMonth = firstThursdayRelease(today.year, today.month.number)
        if (thisMonth <= now) return thisMonth
        return if (today.month.number == JANUARY) {
            firstThursdayRelease(today.year - 1, DECEMBER)
        } else {
            firstThursdayRelease(today.year, today.month.number - 1)
        }
    }

    /**
     * How far through the current wipe cycle [now] sits, in `0f..1f`.
     *
     * Cycles are not a fixed length — the gap between two first-Thursdays runs
     * 28 to 35 days — so this is measured against the actual pair surrounding
     * [now] rather than a nominal month.
     */
    fun cycleProgress(now: Instant = Clock.System.now()): Float {
        val start = previousAtOrBefore(now)
        val end = nextAfter(now)
        val total = (end - start).inWholeSeconds
        if (total <= 0L) return 0f
        val elapsed = (now - start).inWholeSeconds
        return (elapsed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    private fun firstThursdayRelease(year: Int, month: Int): Instant {
        // The first Thursday is always within the first seven days.
        val thursday = (1..7)
            .map { LocalDate(year, month, it) }
            .first { it.dayOfWeek == DayOfWeek.THURSDAY }
        // atTime avoids the deprecated monthNumber/dayOfMonth constructor.
        return thursday.atTime(hour = RELEASE_HOUR_LOCAL, minute = 0).toInstant(RELEASE_ZONE)
    }

    private const val DECEMBER = 12
    private const val JANUARY = 1
}
