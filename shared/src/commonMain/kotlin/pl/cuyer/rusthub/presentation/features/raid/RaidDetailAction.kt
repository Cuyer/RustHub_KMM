package pl.cuyer.rusthub.presentation.features.raid

sealed interface RaidDetailAction {
    data object OnEdit : RaidDetailAction
    data object OnDelete : RaidDetailAction
    data class OnRefresh(val initial: Boolean) : RaidDetailAction
    data class OnPresenceWindowSelected(val hours: Int) : RaidDetailAction
}
