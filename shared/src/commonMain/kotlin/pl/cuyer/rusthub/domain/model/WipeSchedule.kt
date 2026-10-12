package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.biweekly
import pl.cuyer.rusthub.daily
import pl.cuyer.rusthub.monthly
import pl.cuyer.rusthub.twice_weekly
import pl.cuyer.rusthub.weekly
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
enum class WipeSchedule {
    DAILY,
    TWICE_WEEKLY,
    WEEKLY,
    BIWEEKLY,
    MONTHLY;

    companion object {
        fun fromDisplayName(displayName: String, stringProvider: StringProvider): WipeSchedule? =
            entries.firstOrNull { it.displayName(stringProvider) == displayName }
    }
}

fun WipeSchedule.displayName(stringProvider: StringProvider): String =
    when (this) {
        WipeSchedule.DAILY -> stringProvider.get(SharedRes.strings.daily)
        WipeSchedule.TWICE_WEEKLY -> stringProvider.get(SharedRes.strings.twice_weekly)
        WipeSchedule.WEEKLY -> stringProvider.get(SharedRes.strings.weekly)
        WipeSchedule.BIWEEKLY -> stringProvider.get(SharedRes.strings.biweekly)
        WipeSchedule.MONTHLY -> stringProvider.get(SharedRes.strings.monthly)
    }