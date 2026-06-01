//
//  ObservableServerDetailsViewModel.swift
//  iosApp
//
//  Block 03 — Server detail. SwiftUI wrapper around the shared
//  `ServerDetailsViewModel`. Resolves the parameterised factory through
//  `KoinDI.shared.serverDetails(id:name:)`.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableServerDetailsViewModel: ObservableViewModel<ServerDetailsState> {

    private let vm: ServerDetailsViewModel

    init(id: Int64, name: String) {
        let resolved = KoinDI.shared.serverDetails(id: id, name: name)
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    // MARK: - Intent forwarding

    func onAction(_ action: ServerDetailsAction) {
        vm.onAction(action: action)
    }

    func toggleFavourite() {
        vm.onAction(action: ServerDetailsActionOnToggleFavourite.shared)
    }

    func subscribe() {
        vm.onAction(action: ServerDetailsActionOnSubscribe.shared)
    }

    func dismissNotificationInfo() {
        vm.onAction(action: ServerDetailsActionOnDismissNotificationInfo.shared)
    }

    func share() {
        vm.onAction(action: ServerDetailsActionOnShare.shared)
    }

    func showMap() {
        vm.onAction(action: ServerDetailsActionOnShowMap.shared)
    }

    func dismissMap() {
        vm.onAction(action: ServerDetailsActionOnDismissMap.shared)
    }

    func saveToClipboard(_ ipAddress: String) {
        vm.onAction(action: ServerDetailsActionOnSaveToClipboard(ipAddress: ipAddress))
    }
}
