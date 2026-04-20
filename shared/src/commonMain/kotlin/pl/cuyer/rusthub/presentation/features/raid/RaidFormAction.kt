package pl.cuyer.rusthub.presentation.features.raid

sealed interface RaidFormAction {
    data class OnNameChange(val value: String) : RaidFormAction
    data class OnDateTimeChange(val value: String) : RaidFormAction
    data object OnAddPlayersClick : RaidFormAction
    data class OnSearchQueryChange(val value: String) : RaidFormAction
    data object OnSearchUser : RaidFormAction
    data class OnToggleFoundUser(val id: String) : RaidFormAction
    data object OnAddFoundUsers : RaidFormAction
    data object OnDismissSearch : RaidFormAction
    data class OnRemoveSteamId(val id: String) : RaidFormAction
    data class OnDescriptionChange(val value: String) : RaidFormAction
    data class OnToggleNotifications(val enabled: Boolean) : RaidFormAction
    data object OnDismissNotificationsExplainer : RaidFormAction
    data object OnUpgradeClick : RaidFormAction
    data object OnSave : RaidFormAction
}
