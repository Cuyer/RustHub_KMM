package pl.cuyer.rusthub.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch

fun Throwable.rethrowIfCancellation() {
    if (this is CancellationException) throw this
}

fun <T> Flow<T>.catchAndLog(action: suspend (Throwable) -> Unit = {}): Flow<T> =
    catch { e ->
        e.rethrowIfCancellation()
        CrashReporter.recordException(e)
        action(e)
    }
