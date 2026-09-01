package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import pl.cuyer.rusthub.domain.model.FreeTierLimits
import pl.cuyer.rusthub.domain.model.ServerPlayerCandidate
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterAvailability
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterReason
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.presentation.model.ServerListItemUi

enum class RaidPlayerPickerMode {
    SERVER,
    MANUAL,
}

/** Why the chosen raid moment is not acceptable, surfaced inline on the date/time field. */
enum class RaidDateTimeError {
    IN_PAST,
    UNPARSEABLE,
}

@Immutable
data class RaidFormState(
    val id: String? = null,
    val name: String = "",
    /** Machine form, `yyyy-MM-dd HH:mm`. [formattedDateTime] is what the field renders. */
    val dateTime: String = "",
    val formattedDateTime: String = "",
    val dateTimeError: RaidDateTimeError? = null,
    val datePickerVisible: Boolean = false,
    val timePickerVisible: Boolean = false,
    /** UTC-midnight epoch millis for the day the pickers open on, and the earliest selectable day. */
    val datePickerInitialUtcMillis: Long = 0L,
    val minSelectableDateUtcMillis: Long = 0L,
    val timePickerInitialHour: Int = 0,
    val timePickerInitialMinute: Int = 0,
    val steamIds: ImmutableList<String> = persistentListOf(),
    val knownUsers: ImmutableMap<String, SteamUser> = persistentMapOf(),
    val description: String = "",
    val nameError: Boolean = false,
    val searchDialogVisible: Boolean = false,
    val searchQuery: String = "",
    val searchLoading: Boolean = false,
    val foundUsers: ImmutableList<SteamUser> = persistentListOf(),
    /** [foundUsers] plus still-selected users that dropped out of the latest result set. */
    val visibleFoundUsers: ImmutableList<SteamUser> = persistentListOf(),
    val selectedFoundIds: ImmutableSet<String> = persistentSetOf(),
    val selectedFoundUsers: ImmutableMap<String, SteamUser> = persistentMapOf(),
    val searchNotFound: Boolean = false,
    val searchAmbiguous: Boolean = false,
    val searchUnavailable: Boolean = false,
    val searchError: Boolean = false,
    val playerPickerMode: RaidPlayerPickerMode = RaidPlayerPickerMode.SERVER,
    val serverSearchQuery: String = "",
    val serverSearchLoading: Boolean = false,
    val serverSearchResults: ImmutableList<ServerListItemUi> = persistentListOf(),
    val serverSearchNotFound: Boolean = false,
    val serverSearchError: Boolean = false,
    val selectedServer: ServerListItemUi? = null,
    val serverPlayersLoading: Boolean = false,
    val serverPlayers: ImmutableList<ServerPlayerCandidate> = persistentListOf(),
    /** [serverPlayers] narrowed by [serverPlayerFilter]; the screen renders this as-is. */
    val visibleServerPlayers: ImmutableList<ServerPlayerCandidate> = persistentListOf(),
    val serverPlayerFilter: String = "",
    val selectedServerPlayerIds: ImmutableSet<String> = persistentSetOf(),
    val serverRosterAvailability: ServerPlayerRosterAvailability? = null,
    /**
     * Why the roster is unavailable, when it is. Drives whether the picker offers a
     * retry: a NOT_QUERYABLE server cannot be helped by trying again.
     */
    val serverRosterReason: ServerPlayerRosterReason? = null,
    val serverRosterTruncated: Boolean = false,
    val isAddingServerPlayers: Boolean = false,
    val isSaving: Boolean = false,
    val isPrefetchingUsers: Boolean = false,
    val raidStartReminderEnabled: Boolean = false,
    val presenceOfflineToOnlineEnabled: Boolean = false,
    val presenceOnlineToOfflineEnabled: Boolean = false,
    val isPro: Boolean = true,
    val subscriptionKnown: Boolean = false,
    val raidLimit: Int = FreeTierLimits.RAIDS,
) {
    /**
     * The picker keeps one stable height instead of resizing per result count, so the sheet
     * never jumps while the user types, searches or switches tabs.
     */
    val playerPickerHeightFraction: Float = PLAYER_PICKER_HEIGHT_FRACTION

    /**
     * Cancel has to stay reachable, so the footer follows the mode rather than whether anything
     * happens to be addable right now.
     */
    val playerPickerFooterVisible: Boolean = when (playerPickerMode) {
        RaidPlayerPickerMode.SERVER -> selectedServer != null
        RaidPlayerPickerMode.MANUAL -> visibleFoundUsers.isNotEmpty()
    }

    val selectedPlayerPickerCount: Int = when (playerPickerMode) {
        RaidPlayerPickerMode.SERVER -> selectedServerPlayerIds.size
        RaidPlayerPickerMode.MANUAL -> selectedFoundIds.size
    }

    val canSave: Boolean = name.isNotBlank() && !isSaving

    private companion object {
        /** Matches the app's other full-height sheet, `FilterBottomSheet`. */
        const val PLAYER_PICKER_HEIGHT_FRACTION = 0.85f
    }
}
