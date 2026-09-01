package pl.cuyer.rusthub.presentation.features.raid

sealed interface RaidFormAction {
    data class OnNameChange(val value: String) : RaidFormAction
    data object OnDateTimeFieldClick : RaidFormAction

    /** UTC-midnight epoch millis, matching what Material's DatePicker reports. */
    data class OnDatePicked(val utcMillis: Long) : RaidFormAction
    data class OnTimePicked(val hour: Int, val minute: Int) : RaidFormAction
    data object OnDismissDateTimePicker : RaidFormAction
    data object OnAddPlayersClick : RaidFormAction
    data class OnSearchQueryChange(val value: String) : RaidFormAction
    data object OnSearchUser : RaidFormAction
    data class OnToggleFoundUser(val id: String) : RaidFormAction
    data object OnAddFoundUsers : RaidFormAction
    data class OnPlayerPickerModeChange(val mode: RaidPlayerPickerMode) : RaidFormAction
    data class OnServerSearchQueryChange(val value: String) : RaidFormAction
    data object OnSearchServers : RaidFormAction
    data class OnServerSelected(val id: Long) : RaidFormAction
    data object OnChangeServer : RaidFormAction

    /**
     * Re-fetch the roster for the already-selected server.
     *
     * Deliberately not a reuse of [OnServerSelected]: that resolves the server from
     * `serverSearchResults`, which is cleared once a server has been picked, so
     * replaying it would select nothing.
     */
    data object OnRetryServerRoster : RaidFormAction
    data class OnServerPlayerFilterChange(val value: String) : RaidFormAction
    data class OnToggleServerPlayer(val sourcePlayerId: String) : RaidFormAction
    data object OnAddServerPlayers : RaidFormAction
    data object OnDismissSearch : RaidFormAction
    data class OnRemoveSteamId(val id: String) : RaidFormAction
    data class OnDescriptionChange(val value: String) : RaidFormAction
    data class OnToggleRaidStartReminder(val enabled: Boolean) : RaidFormAction
    data class OnTogglePresenceOfflineToOnline(val enabled: Boolean) : RaidFormAction
    data class OnTogglePresenceOnlineToOffline(val enabled: Boolean) : RaidFormAction
    data object OnResume : RaidFormAction
    data object OnUpgradeClick : RaidFormAction
    data object OnSave : RaidFormAction
}
