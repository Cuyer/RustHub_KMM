package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.model.RaidTimingUi

@Immutable
data class RaidSchedulerState(
    val raids: ImmutableList<Raid> = persistentListOf(),
    /** Pre-formatted date label and countdown per raid id, re-emitted on every minute tick. */
    val raidTimings: ImmutableMap<String, RaidTimingUi> = persistentMapOf(),
    val selectedIds: ImmutableSet<String> = persistentSetOf(),
    val users: ImmutableMap<String, SteamUser?> = persistentMapOf(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isConnected: Boolean = true,
    val hasError: Boolean = false,
    val isPro: Boolean = true,
    val subscriptionKnown: Boolean = false,
    val raidLimit: Int = FreeTierLimits.RAIDS,
)
