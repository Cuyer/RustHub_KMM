package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class SteamPresenceEntry(
    val steamId: String,
    val hourEpochSeconds: Long,
    val personaState: Int,
    val recordedAtEpochSeconds: Long,
    /** Quarter-hours of this bucket observed online, ascending. Empty on pre-aggregate rows. */
    val onlineQuarters: List<Int> = emptyList(),
    /** Observations merged into this bucket. 0 means unknown occupancy, not "never online". */
    val sampleCount: Int = 0,
)

