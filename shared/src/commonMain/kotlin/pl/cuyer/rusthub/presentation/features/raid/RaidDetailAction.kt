package pl.cuyer.rusthub.presentation.features.raid

sealed interface RaidDetailAction {
    data object OnEdit : RaidDetailAction
    data object OnDelete : RaidDetailAction

    /** Screen came back to the foreground; the ViewModel decides if that is a first load. */
    data object OnResume : RaidDetailAction
    data object OnRefresh : RaidDetailAction
    data class OnPresenceWindowSelected(val hours: Int) : RaidDetailAction
}
