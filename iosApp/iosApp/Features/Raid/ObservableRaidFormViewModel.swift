//
//  ObservableRaidFormViewModel.swift
//  iosApp
//
//  Block 06 — Raid form. Wraps `RaidFormViewModel(raid?, …)`. Pre-fills
//  fields when editing an existing raid, otherwise opens an empty form.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableRaidFormViewModel: ObservableViewModel<RaidFormState> {

    private let vm: RaidFormViewModel

    init(raid: Raid? = nil) {
        let resolved = KoinDI.shared.raidForm(raid: raid)
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    // Field setters
    func setName(_ value: String)        { vm.onAction(action: RaidFormActionOnNameChange(value: value)) }
    func setDateTime(_ value: String)    { vm.onAction(action: RaidFormActionOnDateTimeChange(value: value)) }
    func setDescription(_ value: String) { vm.onAction(action: RaidFormActionOnDescriptionChange(value: value)) }

    // Steam search dialog
    func openSearchDialog()   { vm.onAction(action: RaidFormActionOnAddPlayersClick.shared) }
    func dismissSearch()      { vm.onAction(action: RaidFormActionOnDismissSearch.shared) }
    func setSearchQuery(_ q: String) {
        vm.onAction(action: RaidFormActionOnSearchQueryChange(value: q))
    }
    func searchUsers()        { vm.onAction(action: RaidFormActionOnSearchUser.shared) }
    func toggleFoundUser(_ id: String) {
        vm.onAction(action: RaidFormActionOnToggleFoundUser(id: id))
    }
    func addFoundUsers()      { vm.onAction(action: RaidFormActionOnAddFoundUsers.shared) }
    func removeSteamId(_ id: String) {
        vm.onAction(action: RaidFormActionOnRemoveSteamId(id: id))
    }

    // Toggles
    func setRaidStartReminder(_ enabled: Bool) {
        vm.onAction(action: RaidFormActionOnToggleRaidStartReminder(enabled: enabled))
    }
    func setOfflineToOnline(_ enabled: Bool) {
        vm.onAction(action: RaidFormActionOnTogglePresenceOfflineToOnline(enabled: enabled))
    }
    func setOnlineToOffline(_ enabled: Bool) {
        vm.onAction(action: RaidFormActionOnTogglePresenceOnlineToOffline(enabled: enabled))
    }

    // Lifecycle / save
    func resume() { vm.onAction(action: RaidFormActionOnResume.shared) }
    func upgrade(){ vm.onAction(action: RaidFormActionOnUpgradeClick.shared) }
    func save()   { vm.onAction(action: RaidFormActionOnSave.shared) }
}
