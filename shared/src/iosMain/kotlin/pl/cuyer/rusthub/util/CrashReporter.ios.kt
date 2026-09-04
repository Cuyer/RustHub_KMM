package pl.cuyer.rusthub.util

actual object CrashReporter {
    private var bridge: CrashReporterBridge? = null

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
}

private data class CrashReporterBridge(
    val log: (String) -> Unit,
    val recordException: (String, String?) -> Unit,
    val setUserId: (String?) -> Unit,
)
