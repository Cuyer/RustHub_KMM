package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.model.SteamUser

@Immutable
data class RaidDetailState(
    val raid: Raid,
    val formattedRaidDateTime: String = "",
    val timeToRaidText: String = "",
    val users: Map<String, SteamUser?> = emptyMap(),
    val presence: Map<String, List<SteamPresenceEntry>> = emptyMap(),
    val presenceWindowHours: Int = 24,
    val presenceWindowLabel: String = "",
    val presenceFromEpochSeconds: Long = 0L,
    val presenceToEpochSeconds: Long = 0L,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isConnected: Boolean = true,
    val isDeleting: Boolean = false,
)
