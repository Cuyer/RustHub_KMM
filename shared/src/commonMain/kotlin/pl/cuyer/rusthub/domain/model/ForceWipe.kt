package pl.cuyer.rusthub.domain.model

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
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

    /** Facepunch ships the monthly update around 19:00 UTC. */
    private const val RELEASE_HOUR_UTC = 19

    /**
     * The next force wipe strictly after [now].
     *
     * On force-wipe day the wipe stays "next" only until the release hour
     * passes; after that the answer rolls to the following month.
     */
    fun nextAfter(now: Instant = Clock.System.now()): Instant {
        val today = now.toLocalDateTime(TimeZone.UTC).date
        val thisMonth = firstThursdayRelease(today.year, today.monthNumber)
        if (thisMonth > now) return thisMonth
        return if (today.monthNumber == DECEMBER) {
            firstThursdayRelease(today.year + 1, 1)
        } else {
            firstThursdayRelease(today.year, today.monthNumber + 1)
        }
    }

    /** Time remaining until the next force wipe; never negative. */
    fun timeUntilNext(now: Instant = Clock.System.now()): Duration =
        (nextAfter(now) - now).coerceAtLeast(Duration.ZERO)

    private fun firstThursdayRelease(year: Int, month: Int): Instant {
        // The first Thursday is always within the first seven days.
        val thursday = (1..7)
            .map { LocalDate(year, month, it) }
            .first { it.dayOfWeek == DayOfWeek.THURSDAY }
        return LocalDateTime(
            year = thursday.year,
            monthNumber = thursday.monthNumber,
            dayOfMonth = thursday.dayOfMonth,
            hour = RELEASE_HOUR_UTC,
            minute = 0,
        ).toInstant(TimeZone.UTC)
    }

    private const val DECEMBER = 12
}
