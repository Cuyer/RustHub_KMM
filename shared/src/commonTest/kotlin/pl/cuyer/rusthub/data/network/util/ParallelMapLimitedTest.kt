package pl.cuyer.rusthub.data.network.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParallelMapLimitedTest {
    @Test
    fun respectsTheConcurrencyLimit() = runBlocking {
        val guard = Mutex()
        var running = 0
        var peak = 0

        val results = (1..8).parallelMapLimited(maxConcurrency = 3) { value ->
            guard.withLock {
                running += 1
                peak = maxOf(peak, running)
            }
            delay(10)
            guard.withLock {
                running -= 1
            }
            value * 2
        }

        assertEquals((1..8).map { it * 2 }, results)
        assertTrue(peak <= 3)
    }
}
