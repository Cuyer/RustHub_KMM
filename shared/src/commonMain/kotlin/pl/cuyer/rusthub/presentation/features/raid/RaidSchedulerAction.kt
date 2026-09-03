package pl.cuyer.rusthub.presentation.features.raid

import pl.cuyer.rusthub.domain.model.Raid

sealed interface RaidSchedulerAction {
    data object OnAddClick : RaidSchedulerAction
    data class OnRaidLongClick(val id: String) : RaidSchedulerAction
    data class OnRaidSwiped(val id: String) : RaidSchedulerAction
    data class OnMoveRaid(val from: Int, val to: Int) : RaidSchedulerAction
    data object OnDeleteSelected : RaidSchedulerAction
    data object OnClearSelection : RaidSchedulerAction
    data object OnEditSelected : RaidSchedulerAction
    data class OnNavigateToRaid(val raid: Raid): RaidSchedulerAction
    data object OnUpgradeClick : RaidSchedulerAction
    data object OnResume : RaidSchedulerAction
    data object OnRefresh : RaidSchedulerAction

    /**
     * Sent by the screen once per empty list under an automated run
     * (`isAutomatedRun()`): the store screenshots need a scheduler with raids
     * on it, and a fresh guest install has none. Never dispatched otherwise.
     */
    data object OnSeedDemoRaids : RaidSchedulerAction

    /**
     * Sent by the screen once per entry under an automated run: the store
     * screenshots show the PRO scheduler (no free-plan banner, no limit),
     * whatever the store says about the guest the run signed in as.
     */
    data object OnAutomatedRun : RaidSchedulerAction
}
