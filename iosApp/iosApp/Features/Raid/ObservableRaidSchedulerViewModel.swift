//
//  ObservableRaidSchedulerViewModel.swift
//  iosApp
//
//  Block 06 — Raid scheduler. Wraps the shared `RaidSchedulerViewModel`,
//  forwards every action verb the scheduler list view needs.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableRaidSchedulerViewModel: ObservableViewModel<RaidSchedulerState> {

    private let vm: RaidSchedulerViewModel

    init() {
        let resolved = KoinDI.shared.raidScheduler()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func onAction(_ action: RaidSchedulerAction) { vm.onAction(action: action) }

    func addRaid()       { vm.onAction(action: RaidSchedulerActionOnAddClick.shared) }
    func deleteSelected(){ vm.onAction(action: RaidSchedulerActionOnDeleteSelected.shared) }
    func editSelected()  { vm.onAction(action: RaidSchedulerActionOnEditSelected.shared) }
    func upgrade()       { vm.onAction(action: RaidSchedulerActionOnUpgradeClick.shared) }
    func resume()        { vm.onAction(action: RaidSchedulerActionOnResume.shared) }
    func refresh()       { vm.onAction(action: RaidSchedulerActionOnRefresh.shared) }

    func longPress(id: String) {
        vm.onAction(action: RaidSchedulerActionOnRaidLongClick(id: id))
    }

    func swipe(id: String) {
        vm.onAction(action: RaidSchedulerActionOnRaidSwiped(id: id))
    }

    func tap(_ raid: Raid) {
        vm.onAction(action: RaidSchedulerActionOnNavigateToRaid(raid: raid))
    }
}
