//
//  ObservableMonumentDetailsViewModel.swift
//  iosApp
//
//  Block 05 — Monument detail. Unlike Server / Item, the shared
//  `MonumentDetailsViewModel` is purely passive — it has no `uiEvent`
//  channel and no `onAction` method. It just resolves a slug and republishes
//  state from `getMonumentDetailsUseCase` + `monumentSyncDataSource`.
//
//  So this wrapper does NOT extend `ObservableViewModel<S>`. It mirrors only
//  the `state` flow into a `@Published` property.
//

import Combine
import Foundation
import shared

@MainActor
final class ObservableMonumentDetailsViewModel: ObservableObject {

    private let vm: MonumentDetailsViewModel
    private var stateCloseable: Closeable?

    @Published private(set) var state: MonumentDetailsState

    init(slug: String) {
        let resolved = KoinDI.shared.monumentDetails(slug: slug)
        self.vm = resolved

        guard let initial = resolved.state.value as? MonumentDetailsState else {
            fatalError("MonumentDetailsViewModel.state.value was unexpectedly nil")
        }
        self.state = initial

        stateCloseable = FlowsKt.subscribe(flow: resolved.state) { [weak self] value in
            guard let typed = value as? MonumentDetailsState else { return }
            Task { @MainActor [weak self] in
                self?.state = typed
            }
        }
    }

    deinit {
        stateCloseable?.close()
    }
}
