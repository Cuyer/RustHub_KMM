package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.SteamUser

@Immutable
data class RaidFormState(
    val id: String? = null,
    val name: String = "",
    val dateTime: String = "",
    val steamIds: ImmutableList<String> = persistentListOf(),
    val knownUsers: ImmutableMap<String, SteamUser> = persistentMapOf(),
    val description: String = "",
    val nameError: Boolean = false,
    val searchDialogVisible: Boolean = false,
    val searchQuery: String = "",
    val searchLoading: Boolean = false,
    val foundUsers: ImmutableList<SteamUser> = persistentListOf(),
    val selectedFoundIds: ImmutableSet<String> = persistentSetOf(),
    val searchNotFound: Boolean = false,
    val isSaving: Boolean = false,
    val isPrefetchingUsers: Boolean = false,
    val raidStartReminderEnabled: Boolean = false,
    val presenceOfflineToOnlineEnabled: Boolean = false,
    val presenceOnlineToOfflineEnabled: Boolean = false,
    val isPro: Boolean = true,
    val subscriptionKnown: Boolean = false,
    val raidLimit: Int = FreeTierLimits.RAIDS,
)
