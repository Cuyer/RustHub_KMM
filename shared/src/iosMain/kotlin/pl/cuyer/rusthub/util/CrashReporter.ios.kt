package pl.cuyer.rusthub.util

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.ReportUnhandledExceptionHook
import kotlin.native.setUnhandledExceptionHook
import kotlin.native.terminateWithUnhandledException

actual object CrashReporter {
    private var bridge: CrashReporterBridge? = null
    private var unhandledExceptionHookInstalled = false

    fun configure(
        log: (String) -> Unit,
        recordException: (String, String?) -> Unit,
        setUserId: (String?) -> Unit,
    ) {
        bridge = CrashReporterBridge(
            log = log,
            recordException = recordException,
            setUserId = setUserId,
        )
        installUnhandledExceptionHook()
    }

    actual fun log(message: String) {
        bridge?.log?.invoke(message)
    }

    actual fun recordException(throwable: Throwable) {
        // Filtered at the sink rather than by callers - see isWorthReporting
        // for why the caller-side check was not enough.
        if (!throwable.isWorthReporting()) return
        bridge?.recordException?.invoke(
            throwable.message ?: throwable.toString(),
            throwable.toString(),
        )
    }

    actual fun setUserId(userId: String?) {
        bridge?.setUserId?.invoke(userId)
    }

    /**
     * Reports an exception nothing caught before Kotlin/Native aborts on it.
     *
     * A coroutine that fails without a handler, the Recomposer's included, ends the process in
     * `abort()`, and that is all its crash report said: 1.0.11's iPad crash ("Key ServerList
     * ... was used multiple times") arrived as `abort() called` under a sqlite3 frame, and
     * naming it took a rebuilt dSYM and a simulator. The exception now goes into that report's
     * log and in as a non-fatal of its own, unfiltered, since it ended the process.
     *
     * The hook then terminates as before. One that returned would leave the process running,
     * and a failed Recomposer behind a live screen is a frozen app rather than a crash.
     */
    @OptIn(ExperimentalNativeApi::class)
    private fun installUnhandledExceptionHook() {
        if (unhandledExceptionHookInstalled) return
        unhandledExceptionHookInstalled = true
        var previousHook: ReportUnhandledExceptionHook? = null
        previousHook = setUnhandledExceptionHook { throwable ->
            bridge?.let { bridge ->
                val trace = throwable.stackTraceToString()
                bridge.log("Uncaught Kotlin exception: $trace")
                bridge.recordException(throwable.message ?: throwable.toString(), trace)
            }
            previousHook?.invoke(throwable)
            terminateWithUnhandledException(throwable)
        }
    }
}

private data class CrashReporterBridge(
    val log: (String) -> Unit,
    val recordException: (String, String?) -> Unit,
    val setUserId: (String?) -> Unit,
)
