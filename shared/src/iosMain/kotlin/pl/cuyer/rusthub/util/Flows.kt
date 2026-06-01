package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.util.Flows.subscribe

/**
 * Cancellation handle returned by [subscribe] / [Flows.subscribe]. Held by the
 * Swift `ObservableViewModel` wrapper and closed in `deinit`.
 */
class Closeable(private val job: Job) {
    fun close() {
        job.cancel()
    }
}

/**
 * Top-level helper exposed to Swift as `FlowsKt.subscribe(flow:onEach:)`.
 *
 * Bridges a Kotlin [Flow] to a callback driven on the main dispatcher. The
 * Swift `ObservableViewModel` base class uses this to mirror `state`
 * (`StateFlow<S>`) into a `@Published` property and to forward `uiEvent` events
 * into a `PassthroughSubject`. Cancellation is the caller's responsibility:
 * close the returned [Closeable] when the consumer is torn down.
 */
fun <T : Any> subscribe(flow: Flow<T>, onEach: (T) -> Unit): Closeable {
    val scope = CoroutineScope(Dispatchers.Main)
    val job = scope.launch {
        flow.collect { value ->
            onEach(value)
        }
    }
    return Closeable(job)
}

/**
 * Object form of [subscribe] for callers that prefer `Flows.shared.subscribe(...)`.
 * Delegates to the top-level function so both Swift call sites stay in sync.
 */
object Flows {
    fun <T : Any> subscribe(flow: Flow<T>, onEach: (T) -> Unit): Closeable =
        pl.cuyer.rusthub.util.subscribe(flow, onEach)
}

/**
 * Empty `Flow<UiEvent>` for VMs that don't emit UI events. Used by Swift
 * wrappers around VMs whose Kotlin counterparts have no `uiEvent` field
 * (e.g. `StartupViewModel`, `ItemDetailsViewModel`).
 */
fun emptyUiEventFlow(): Flow<UiEvent> = emptyFlow()
