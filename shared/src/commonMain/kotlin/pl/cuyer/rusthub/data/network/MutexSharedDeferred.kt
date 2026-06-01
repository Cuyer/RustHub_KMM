package pl.cuyer.rusthub.data.network

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Deduplicates concurrent calls to an idempotent suspend block. The first
 * caller starts the work in [scope] and subsequent callers that arrive while
 * the work is still in flight `await` the same [Deferred].
 *
 * The async is launched on an internal [SupervisorJob]-backed scope rather
 * than on the calling coroutine, so a single caller cancelling its `await`
 * does not cancel the shared work that other callers are waiting on.
 *
 * Previous revision used `coroutineScope { async { ... } }` inside the
 * `mutex.withLock { ... }`. Because `coroutineScope` does not return until
 * all of its children complete, the lock was held for the entire duration of
 * `block()` and the class degraded to a plain serializing Mutex with no
 * actual sharing of the in-flight Deferred. See git blame for context.
 */
internal class MutexSharedDeferred<T>(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val mutex = Mutex()
    private var deferred: Deferred<T>? = null

    suspend fun run(block: suspend () -> T): T {
        val current = mutex.withLock {
            deferred?.takeIf { !it.isCompleted }
                ?: scope.async { block() }.also { deferred = it }
        }
        return try {
            current.await()
        } finally {
            mutex.withLock {
                if (deferred === current) {
                    deferred = null
                }
            }
        }
    }
}
