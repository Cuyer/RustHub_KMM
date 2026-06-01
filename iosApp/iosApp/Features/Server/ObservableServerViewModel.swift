//
//  ObservableServerViewModel.swift
//  iosApp
//
//  Block 03 — Server. SwiftUI wrapper around the shared `ServerViewModel`.
//
//  In addition to the standard `state` mirror (from `ObservableViewModel<S>`),
//  this wrapper owns an `IosPagingPresenter<ServerListItemUi>` that consumes
//  `vm.paging` (a `Flow<PagingData<ServerListItemUi>>`) and republishes the
//  current page snapshot as `@Published var items: [ServerListItemUi]`.
//
//  SwiftUI screens render `items` directly with `ForEach` — there's no
//  equivalent of `LazyPagingItems` on iOS, so we keep the snapshot in memory
//  and let `List` virtualisation handle row reuse.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableServerViewModel: ObservableViewModel<ServerState> {

    private let vm: ServerViewModel
    private let presenter: IosPagingPresenter<ServerListItemUi>

    private var snapshotCloseable: Closeable?
    private var loadStateCloseable: Closeable?

    /// Current snapshot of paged rows. Re-emits whenever a new page arrives or
    /// items are invalidated.
    @Published private(set) var items: [ServerListItemUi] = []

    /// Latest combined load states (refresh / append / prepend). `nil` until
    /// the first state arrives.
    @Published private(set) var loadStates: IosCombinedLoadStates?

    init() {
        let resolved = KoinDI.shared.server()
        self.vm = resolved
        self.presenter = IosPagingPresenter<ServerListItemUi>()

        super.init(state: resolved.state, events: resolved.uiEvent)

        // Subscribe to paging snapshots.
        snapshotCloseable = FlowsKt.subscribe(flow: presenter.snapshot) { [weak self] value in
            guard let typed = value as? [ServerListItemUi] else { return }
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

        // Hand the presenter the VM's paging flow.
        presenter.start(flow: resolved.paging)
    }

    deinit {
        snapshotCloseable?.close()
        loadStateCloseable?.close()
        presenter.close()
    }

    // MARK: - Intent forwarding

    func onAction(_ action: ServerAction) {
        vm.onAction(action: action)
    }

    func search(_ query: String) {
        vm.onAction(action: ServerActionOnSearch(query: query))
    }

    func refresh() {
        vm.onAction(action: ServerActionOnRefresh.shared)
        presenter.refresh()
    }

    func clearFilters() {
        vm.onAction(action: ServerActionOnClearFilters.shared)
    }

    func clearSearch() {
        vm.onAction(action: ServerActionOnClearSearchQuery.shared)
    }

    func tapServer(id: Int64, name: String) {
        vm.onAction(action: ServerActionOnServerClick(id: id, name: name))
    }

    func longPressServer(ipAddress: String?) {
        vm.onAction(action: ServerActionOnLongServerClick(ipAddress: ipAddress))
    }
}
