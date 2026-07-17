package pl.cuyer.rusthub.data.local

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.util.CrashReporter

abstract class Queries(
    protected val db: RustHubDatabase
) {
    protected inline fun safeExecute(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
        }
    }

    protected inline fun <T> safeQuery(default: T, block: () -> T): T {
        return try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            default
        }
    }

    protected suspend inline fun safeExecuteAsync(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
        }
    }

    protected suspend inline fun <T> safeQueryAsync(
        default: T,
        block: suspend () -> T,
    ): T {
        return try {
            block()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
            default
        }
    }

    protected suspend inline fun <T> writeTransaction(
        crossinline block: suspend () -> T,
    ): T {
        return db.useWriterConnection { transactor ->
            transactor.immediateTransaction {
                block()
            }
        }
    }
}
