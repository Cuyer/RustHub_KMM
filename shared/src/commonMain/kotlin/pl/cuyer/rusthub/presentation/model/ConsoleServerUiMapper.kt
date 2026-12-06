package pl.cuyer.rusthub.presentation.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.console_last_wipe_not_seen
import pl.cuyer.rusthub.days_ago
import pl.cuyer.rusthub.hours_ago
import pl.cuyer.rusthub.minutes_ago
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.plural
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

fun formatConsoleLastWipe(
    lastWipeAt: Instant?,
    now: Instant,
    strings: StringProvider,
): String {
    if (lastWipeAt == null) return strings.get(SharedRes.strings.console_last_wipe_not_seen)
    val elapsed = now - lastWipeAt
    return when {
        elapsed.inWholeDays >= 1 -> strings.plural(SharedRes.plurals.days_ago, elapsed.inWholeDays)
        elapsed.inWholeHours >= 1 -> strings.plural(SharedRes.plurals.hours_ago, elapsed.inWholeHours)
        else -> strings.plural(SharedRes.plurals.minutes_ago, elapsed.inWholeMinutes.coerceAtLeast(0))
    }
}

fun isConsoleServerNoLongerListed(lastSeenAt: Instant?, now: Instant): Boolean =
    lastSeenAt != null && now - lastSeenAt >= 1.days
