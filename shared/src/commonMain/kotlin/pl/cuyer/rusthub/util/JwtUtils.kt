@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.days
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import kotlin.time.Duration
import kotlin.time.ExperimentalTime


fun formatExpiration(duration: Duration, stringProvider: StringProvider): String {
    val days = duration.inWholeDays
    val hours = duration.inWholeHours % 24
    val minutes = duration.inWholeMinutes % 60
    return if (days > 0) {
        // The separator lives here, not in the resource: several locales write
        // the unit with a leading space and the resource pipeline strips it,
        // which rendered "6days".
        "$days ${stringProvider.get(SharedRes.strings.days).trim()}"
    } else {
        buildString {
            if (hours > 0) append("${hours}h ")
            append("${minutes}m")
        }
    }
}