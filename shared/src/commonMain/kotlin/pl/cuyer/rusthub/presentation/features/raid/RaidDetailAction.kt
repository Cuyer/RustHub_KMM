package pl.cuyer.rusthub.presentation.features.raid

sealed interface RaidDetailAction {
    data object OnEdit : RaidDetailAction
    data object OnDelete : RaidDetailAction
    data object OnRefresh : RaidDetailAction
}

