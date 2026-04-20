package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamUser

@Immutable
data class RaidSchedulerState(
    val raids: List<Raid> = emptyList(),
    val selectedIds: Set<String> = emptySet(),
    val users: Map<String, SteamUser?> = emptyMap(),
    val isRefreshing: Boolean = true,
    val isConnected: Boolean = true,
    val hasError: Boolean = false,
    val isPro: Boolean = false,
)
