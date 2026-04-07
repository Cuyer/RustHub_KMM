package pl.cuyer.rusthub.util

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class KeyedSingleFlightRunner<T> {
    private val mutex = Mutex()
    private val deferredByKey = mutableMapOf<String, Deferred<T>>()

    suspend fun run(key: String, block: suspend () -> T): T {
        val current = mutex.withLock {
            deferredByKey[key]?.takeIf { it.isActive } ?: coroutineScope {
                async { block() }.also { deferredByKey[key] = it }
            }
        }
        return try {
            current.await()
        } finally {
            mutex.withLock {
                if (deferredByKey[key] === current) {
                    deferredByKey.remove(key)
                }
            }
        }
    }
}
