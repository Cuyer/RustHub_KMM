//
//  ObservableMonumentViewModel.swift
//  iosApp
//
//  Block 05 — Monument. Same shape as `ObservableServerViewModel` /
//  `ObservableItemViewModel`: owns an `IosPagingPresenter<Monument>` over the
//  shared VM's `paging: Flow<PagingData<Monument>>`.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableMonumentViewModel: ObservableViewModel<MonumentState> {

    private let vm: MonumentViewModel
    private let presenter: IosPagingPresenter<Monument>

    private var snapshotCloseable: Closeable?
    private var loadStateCloseable: Closeable?

    @Published private(set) var items: [Monument] = []
    @Published private(set) var loadStates: IosCombinedLoadStates?

    init() {
        let resolved = KoinDI.shared.monument()
        self.vm = resolved
        self.presenter = IosPagingPresenter<Monument>()

        super.init(state: resolved.state, events: resolved.uiEvent)

        snapshotCloseable = FlowsKt.subscribe(flow: presenter.snapshot) { [weak self] value in
            guard let typed = value as? [Monument] else { return }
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

    func onAction(_ action: MonumentAction) {
        vm.onAction(action: action)
    }

    func search(_ query: String) {
        vm.onAction(action: MonumentActionOnSearch(query: query))
    }

    func clearSearch() {
        vm.onAction(action: MonumentActionOnClearSearchQuery.shared)
    }

    func refresh() {
        vm.onAction(action: MonumentActionOnRefresh.shared)
        presenter.refresh()
    }

    func selectType(_ type: MonumentType?) {
        vm.onAction(action: MonumentActionOnTypeChange(type: type))
    }

    func tapMonument(slug: String) {
        vm.onAction(action: MonumentActionOnMonumentClick(slug: slug))
    }
}
