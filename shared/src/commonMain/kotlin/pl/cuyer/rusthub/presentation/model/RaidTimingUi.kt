package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.days_short
import pl.cuyer.rusthub.hours_short
import pl.cuyer.rusthub.its_time_to_raid
import pl.cuyer.rusthub.minutes_short
import pl.cuyer.rusthub.time_to_raid
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.formatLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Pre-formatted raid timing, resolved in the ViewModel so both hosts render the same strings and
 * neither has to read a clock. Mirrors `ForceWipeUi` in the server feature.
 */
@Immutable
data class RaidTimingUi(
    val dateLabel: String,
    val timeToRaidText: String,
)

/**
 * Formats a raid's moment and its countdown from a single [now] read: taking the clock twice can
 * straddle the raid instant and pair "0m" with the wrong label.
 */
@OptIn(ExperimentalTime::class)
fun Raid.toTimingUi(stringProvider: StringProvider, now: Instant): RaidTimingUi {
    val remaining = dateTime.toInstant(TimeZone.currentSystemDefault()) - now
    val minutes = remaining.inWholeMinutes
    val countdown = if (minutes <= 0) {
        null
    } else {
        buildString {
            val days = minutes / (60 * 24)
            val hours = (minutes % (60 * 24)) / 60
            val mins = minutes % 60
            // Non-breaking gaps: the countdown is one figure, so a narrow card
            // wraps before it, never between "8h" and "20m".
            if (days > 0) append("$days${stringProvider.get(SharedRes.strings.days_short)}$UNIT_GAP")
            if (hours > 0) append("$hours${stringProvider.get(SharedRes.strings.hours_short)}$UNIT_GAP")
            append("$mins${stringProvider.get(SharedRes.strings.minutes_short)}")
        }
    }
    return RaidTimingUi(
        dateLabel = formatLocalDateTime(dateTime),
        timeToRaidText = countdown
            ?.let { stringProvider.get(SharedRes.strings.time_to_raid, it) }
            ?: stringProvider.get(SharedRes.strings.its_time_to_raid),
    )
}

/**
 * Delay until the displayed countdown actually changes, so it turns over with the minute instead of
 * drifting by however long the screen has been open.
 *
 * The wake lands just *after* the boundary on purpose: the rendered value is
 * `remaining.inWholeMinutes`, which still reads the old number at the boundary itself and only
 * drops once `remaining` falls below it.
 */
@OptIn(ExperimentalTime::class)
fun Raid.untilNextRaidMinuteTick(now: Instant): Duration {
    val remaining = dateTime.toInstant(TimeZone.currentSystemDefault()) - now
    if (remaining <= Duration.ZERO) return 1.minutes
    val remainder = remaining - remaining.inWholeMinutes.minutes
    return remainder + TICK_SLACK
}

/** Keeps the wake-up on the far side of the boundary, and stops a zero remainder busy-looping. */
private val TICK_SLACK = 1.seconds

/** No-break space, so the units of a countdown stay on one line. */
private const val UNIT_GAP = '\u00A0'
