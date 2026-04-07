package pl.cuyer.rusthub.data.network.util

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

suspend fun <T, R> Iterable<T>.parallelMapLimited(
    maxConcurrency: Int,
    transform: suspend (T) -> R
): List<R> = coroutineScope {
    require(maxConcurrency > 0) { "maxConcurrency must be greater than 0" }
    val semaphore = Semaphore(maxConcurrency)
    map { value ->
        async {
            semaphore.withPermit {
                transform(value)
            }
        }
    }.awaitAll()
}
