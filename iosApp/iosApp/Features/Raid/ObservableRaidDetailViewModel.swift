//
//  ObservableRaidDetailViewModel.swift
//  iosApp
//
//  Block 06 — Raid detail. Wraps `RaidDetailViewModel(raid, …)`. The shared
//  VM observes Steam presence updates and republishes them in state; the
//  Swift `PresenceTimelineBar` reads `state.presence` and redraws on each
//  emission.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableRaidDetailViewModel: ObservableViewModel<RaidDetailState> {

    private let vm: RaidDetailViewModel

    init(raid: Raid) {
        let resolved = KoinDI.shared.raidDetail(raid: raid)
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    func edit()    { vm.onAction(action: RaidDetailActionOnEdit.shared) }
    func delete()  { vm.onAction(action: RaidDetailActionOnDelete.shared) }
    func refresh(initial: Bool = false) {
        vm.onAction(action: RaidDetailActionOnRefresh(initial: initial))
    }
    func selectPresenceWindow(_ hours: Int32) {
        vm.onAction(action: RaidDetailActionOnPresenceWindowSelected(hours: hours))
    }
}
