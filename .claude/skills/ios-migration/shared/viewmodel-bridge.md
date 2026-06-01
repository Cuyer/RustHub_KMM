# StateFlow → SwiftUI bridge

Every shared `*ViewModel` exposes:

- `val state: StateFlow<XxxState>` — current UI state.
- `val uiEvent: Flow<UiEvent>` — one-shot navigation/snackbar/scroll events.
- `fun onAction(action: XxxAction)` (or named methods) — input.
- An internal `coroutineScope` started in `BaseViewModel`.

SwiftUI screens never touch the Kotlin VM directly. Instead they wrap it in
an `ObservableViewModel` adapter (block 00 stamps the base class).

## Pattern

```swift
final class ObservableServerViewModel: ObservableViewModel<ServerState> {
    private let vm: ServerViewModel

    @Published var pagingItems: [ServerListItemUi] = []

    init() {
        let resolved: ServerViewModel = KoinDI.shared.resolve()
        self.vm = resolved
        super.init(state: resolved.state, events: resolved.uiEvent)
    }

    // Forward intents
    func search(_ q: String)        { vm.onAction(action: .OnSearch(query: q)) }
    func toggleFavourite(_ id: Int64) { vm.onAction(action: .OnToggleFavourite(id: id)) }

    deinit { vm.onCleared() } // optional; BaseViewModel cancels its scope
}
```

The base class `ObservableViewModel<S>` (in
`scaffolds/_Common/ObservableViewModel.swift.template`) is roughly:

```swift
@MainActor
class ObservableViewModel<S: AnyObject>: ObservableObject {
    @Published private(set) var state: S
    let uiEvents = PassthroughSubject<UiEvent, Never>()

    private var stateJob: Closeable?
    private var eventJob: Closeable?

    init(state: SkieSwiftStateFlow<S>, events: SkieSwiftFlow<UiEvent>) {
        self.state = state.value
        self.stateJob = FlowsKt.subscribe(state) { [weak self] new in
            self?.state = new
        }
        self.eventJob = FlowsKt.subscribe(events) { [weak self] event in
            self?.uiEvents.send(event)
        }
    }

    deinit {
        stateJob?.close()
        eventJob?.close()
    }
}
```

`FlowsKt.subscribe` is a thin Kotlin helper exposed from `:shared` — block 00
stamps it into
`shared/src/iosMain/kotlin/pl/cuyer/rusthub/util/Flows.ios.kt` if it is not
already present:

```kotlin
package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

class Closeable(private val job: Job) {
    fun close() { job.cancel() }
}

object Flows {
    fun <T : Any> subscribe(flow: Flow<T>, onEach: (T) -> Unit): Closeable {
        val scope = CoroutineScope(Dispatchers.Main)
        val job = scope.launch { flow.collect { onEach(it) } }
        return Closeable(job)
    }
}
```

## Consuming in SwiftUI

```swift
struct ServerListView: View {
    @StateObject private var vm = ObservableServerViewModel()
    @EnvironmentObject private var router: NavigationRouter // path: NavigationPath

    var body: some View {
        List(vm.state.searchQueries, id: \.id) { row in /* ... */ }
            .searchable(text: Binding(
                get: { vm.state.query },
                set: { vm.search($0) }
            ))
            .onReceive(vm.uiEvents) { event in
                handle(event, with: router)
            }
    }
}
```

`handle(_:with:)` translates `UiEvent` → `NavigationPath` mutations
(scaffold lives in `_Common/UiEventHandler.swift.template`).

## Lifecycle gotchas

- `@StateObject` keeps the wrapper alive across re-renders. Do **not** use
  `@ObservedObject` for the top-level VM — you'd recreate it on every parent
  redraw.
- For child screens that take parameters (`ServerDetailsView(id: 1, name: "x")`),
  initialise the `@StateObject` via the `init` shim:

  ```swift
  init(id: Int64, name: String) {
      _vm = StateObject(wrappedValue: ObservableServerDetailsViewModel(id: id, name: name))
  }
  ```

- `deinit` on the wrapper closes the flow subscriptions. The VM's own
  `coroutineScope` is cancelled when the VM is no longer referenced.
