package pl.cuyer.rusthub.util

import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertFailsWith

class CancellationExtensionsTest {
    @Test
    fun rethrowIfCancellationRethrowsCancellation() {
        val cancellation = CancellationException("cancelled")

        assertFailsWith<CancellationException> {
            cancellation.rethrowIfCancellation()
        }
    }

    @Test
    fun rethrowIfCancellationIgnoresNonCancellation() {
        IllegalStateException("boom").rethrowIfCancellation()
    }
}
