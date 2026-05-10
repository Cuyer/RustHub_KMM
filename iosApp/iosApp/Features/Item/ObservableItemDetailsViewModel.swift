//
//  ObservableItemDetailsViewModel.swift
//  iosApp
//
//  Block 04 — Item detail. SwiftUI wrapper around the shared
//  `ItemDetailsViewModel(id, name?)`.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableItemDetailsViewModel: ObservableViewModel<ItemDetailsState> {

    private let vm: ItemDetailsViewModel

    init(id: Int64, name: String?) {
        let resolved = KoinDI.shared.itemDetails(id: id, name: name)
        self.vm = resolved
        super.init(state: resolved.state, events: FlowsKt.emptyUiEventFlow())
    }

    // MARK: - Intent forwarding

    func onAction(_ action: ItemDetailsAction) {
        vm.onAction(action: action)
    }

    func refresh() {
        vm.onAction(action: ItemDetailsActionOnRefresh.shared)
    }

    func setRaidTargetQuantity(_ quantity: Int32) {
        vm.onAction(action: ItemDetailsActionOnRaidTargetQuantityChange(quantity: quantity))
    }

    func setRaidHp(_ hp: Int32) {
        vm.onAction(action: ItemDetailsActionOnRaidHpChange(hp: hp))
    }

    func setRaidCostFilter(_ filter: RaidCostFilterUi) {
        vm.onAction(action: ItemDetailsActionOnRaidCostFilterChange(filter: filter))
    }

    func setRaidCalculatorExpanded(id: String, expanded: Bool) {
        vm.onAction(
            action: ItemDetailsActionOnRaidCalculatorExpandedChange(id: id, expanded: expanded)
        )
    }

    func setRaidCostExpanded(id: String, expanded: Bool) {
        vm.onAction(
            action: ItemDetailsActionOnRaidCostExpandedChange(id: id, expanded: expanded)
        )
    }
}
