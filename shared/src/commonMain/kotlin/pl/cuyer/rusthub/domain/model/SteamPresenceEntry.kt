package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class SteamPresenceEntry(
    val steamId: String,
    val hourEpochSeconds: Long,
    val personaState: Int,
    val recordedAtEpochSeconds: Long,
)

