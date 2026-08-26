//
//  ObservableItemViewModel.swift
//  iosApp
//
//  Block 04 — Item. SwiftUI wrapper around the shared `ItemViewModel`.
//
//  Mirrors `ObservableServerViewModel`: owns an `IosPagingPresenter` for the
//  `paging: Flow<PagingData<ItemSummary>>` exposed by the VM, republishes
//  the snapshot as `@Published var items: [ItemSummary]`.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableItemViewModel: ObservableViewModel<ItemState> {

    private let vm: ItemViewModel
    private let presenter: IosPagingPresenter<ItemSummary>

    private var snapshotCloseable: Closeable?
    private var loadStateCloseable: Closeable?

    @Published private(set) var items: [ItemSummary] = []
    @Published private(set) var loadStates: IosCombinedLoadStates?

    init() {
        let resolved = KoinDI.shared.item()
        self.vm = resolved
        self.presenter = IosPagingPresenter<ItemSummary>()

        super.init(state: resolved.state, events: resolved.uiEvent)

        snapshotCloseable = FlowsKt.subscribe(flow: presenter.snapshot) { [weak self] value in
            guard let typed = value as? [ItemSummary] else { return }
            Task { @MainActor [weak self] in
                self?.items = typed
            }
        }

        loadStateCloseable = FlowsKt.subscribe(flow: presenter.loadStates) { [weak self] value in
            let states = value as? IosCombinedLoadStates
            Task { @MainActor [weak self] in
                self?.loadStates = states
            }
        }

        presenter.start(flow: resolved.paging)
    }

    deinit {
        snapshotCloseable?.close()
        loadStateCloseable?.close()
        presenter.close()
    }

    // MARK: - Intent forwarding

    func onAction(_ action: ItemAction) {
        vm.onAction(action: action)
    }

    func search(_ query: String) {
        vm.onAction(action: ItemActionOnSearch(query: query))
    }

    func clearSearch() {
        vm.onAction(action: ItemActionOnClearSearchQuery.shared)
    }

    func refresh() {
        vm.onAction(action: ItemActionOnRefresh.shared)
        presenter.refresh()
    }

    func tapItem(id: Int64, name: String) {
        vm.onAction(action: ItemActionOnItemClick(id: id, name: name, image: nil))
    }

    func selectCategory(_ category: ItemCategory?) {
        vm.onAction(action: ItemActionOnCategoryChange(category: category))
    }
}
