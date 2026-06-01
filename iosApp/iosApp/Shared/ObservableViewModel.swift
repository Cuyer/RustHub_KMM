//
//  ObservableViewModel.swift
//  iosApp
//
//  Block 00 — Foundation. SwiftUI-friendly wrapper around a shared
//  Kotlin Multiplatform `*ViewModel`.
//
//  Every shared VM exposes:
//    - `val state: StateFlow<XxxState>`
//    - `val uiEvent: Flow<UiEvent>`
//    - `fun onAction(...)` (or named methods)
//
//  SwiftUI screens never touch the Kotlin VM directly. Instead they wrap it
//  in a concrete subclass of `ObservableViewModel<S>` that:
//    - Resolves the VM via `KoinDI.shared.<vm>(...)`.
//    - Calls `super.init(state: resolved.state, events: resolved.uiEvent)`.
//    - Forwards intents (`onAction` / named methods) through wrapper methods.
//
//  See `viewmodel-bridge.md` for the full pattern.
//

import Combine
import Foundation
import shared

@MainActor
class ObservableViewModel<S: AnyObject>: ObservableObject {

    /// Mirrored UI state. Re-emits the latest value of the wrapped
    /// `StateFlow<S>` on the main actor.
    @Published private(set) var state: S

    /// One-shot UI events from the wrapped VM (`Channel<UiEvent>` exposed as
    /// `Flow<UiEvent>`). Subscribe with `.onReceive(vm.uiEvents)` and translate
    /// each event through `UiEventHandler`.
    let uiEvents = PassthroughSubject<UiEvent, Never>()

    private var stateCloseable: Closeable?
    private var eventCloseable: Closeable?

    init(
        state stateFlow: Kotlinx_coroutines_coreStateFlow,
        events eventsFlow: Kotlinx_coroutines_coreFlow
    ) {
        // `StateFlow` always has a current value. Cast it to the bound `S` —
        // the wrapper's generic argument always matches the VM's State type.
        guard let initial = stateFlow.value as? S else {
            fatalError(
                "ObservableViewModel: StateFlow.value was \(String(describing: stateFlow.value)), expected \(S.self)"
            )
        }
        self.state = initial

        // Subscribe to state updates on the main dispatcher (Flows.ios.kt
        // subscribes on Dispatchers.Main, so the callbacks already arrive on
        // the main thread — but we hop through `Task { @MainActor in ... }`
        // to keep the type-checker happy with `@Published` mutation).
        self.stateCloseable = FlowsKt.subscribe(flow: stateFlow) { [weak self] value in
            guard let self = self else { return }
            guard let typed = value as? S else { return }
            Task { @MainActor [weak self] in
                self?.state = typed
            }
        }

        self.eventCloseable = FlowsKt.subscribe(flow: eventsFlow) { [weak self] value in
            guard let self = self else { return }
            guard let event = value as? UiEvent else { return }
            Task { @MainActor [weak self] in
                self?.uiEvents.send(event)
            }
        }
    }

    deinit {
        // Cancellation is best-effort across actor boundaries; the wrapped
        // closeables are themselves thread-safe (cancel a Job).
        stateCloseable?.close()
        eventCloseable?.close()
    }
}
