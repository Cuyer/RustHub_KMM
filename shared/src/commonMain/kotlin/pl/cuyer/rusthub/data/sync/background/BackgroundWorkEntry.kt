package pl.cuyer.rusthub.data.sync.background

/**
 * Where one kind of background work stands in a host's queue, and the rules
 * that move it. Times are epoch seconds.
 *
 * iOS has no WorkManager, so its runner keeps one of these per kind and applies
 * what the Android requests declare: `REPLACE` and `KEEP` unique work, a
 * periodic request whose first run is one period out, and WorkManager's default
 * exponential backoff (30 seconds, doubling, capped at five hours). Pure, so the
 * rules are tested here rather than on a device.
 */
data class BackgroundWorkEntry(
    /** A one-time run is owed from this moment; null when none is queued. */
    val oneTimeDueAt: Long? = null,
    /** The next periodic run; null until the periodic schedule is armed. */
    val periodicDueAt: Long? = null,
    /** Consecutive failed runs, which drive the backoff. */
    val attempts: Int = 0,
) {
    val nextDueAt: Long?
        get() = listOfNotNull(oneTimeDueAt, periodicDueAt).minOrNull()

    fun isDue(now: Long): Boolean = nextDueAt?.let { it <= now } ?: false

    /**
     * `ExistingWorkPolicy.REPLACE`: due after [delaySeconds] (`setInitialDelay`), with the
     * backoff starting over.
     */
    fun enqueueReplacing(now: Long, delaySeconds: Long = 0): BackgroundWorkEntry =
        copy(oneTimeDueAt = now + delaySeconds, attempts = 0)

    /** `ExistingWorkPolicy.KEEP`: a run already queued keeps its time and backoff. */
    fun enqueueKeeping(now: Long): BackgroundWorkEntry =
        if (oneTimeDueAt != null) this else copy(oneTimeDueAt = now)

    /** `WorkManager.cancelUniqueWork`: the queued run and its backoff go; a periodic schedule stays. */
    fun cancelOneTime(): BackgroundWorkEntry = copy(oneTimeDueAt = null, attempts = 0)

    /** `ExistingPeriodicWorkPolicy.KEEP`, with a one-period initial delay. */
    fun armPeriodic(now: Long, periodSeconds: Long): BackgroundWorkEntry =
        if (periodicDueAt != null) this else copy(periodicDueAt = now + periodSeconds)

    /**
     * A run that started at [startedAt] succeeded. It settles what was due when
     * it started; anything queued for later than that stays queued.
     */
    fun afterSuccess(startedAt: Long, now: Long, periodSeconds: Long?): BackgroundWorkEntry =
        copy(
            oneTimeDueAt = oneTimeDueAt?.takeIf { it > startedAt },
            periodicDueAt = periodicDueAt?.let { due ->
                when {
                    due > startedAt -> due
                    periodSeconds != null -> now + periodSeconds
                    // No period to advance by: keeping it would be due forever.
                    else -> null
                }
            },
            attempts = 0,
        )

    /** A run that started at [startedAt] failed: what it covered returns after the backoff. */
    fun afterRetry(startedAt: Long, now: Long): BackgroundWorkEntry {
        val attempt = attempts + 1
        val retryAt = now + backoffSeconds(attempt)
        return copy(
            oneTimeDueAt = oneTimeDueAt?.let { due -> if (due <= startedAt) retryAt else due },
            periodicDueAt = periodicDueAt?.let { due -> if (due <= startedAt) retryAt else due },
            attempts = attempt,
        )
    }

    companion object {
        const val INITIAL_BACKOFF_SECONDS = 30L
        const val MAX_BACKOFF_SECONDS = 5L * 60L * 60L

        /** Delay before retry number [attempt] (1-based). */
        fun backoffSeconds(attempt: Int): Long {
            val doublings = (attempt - 1).coerceIn(0, 30)
            return (INITIAL_BACKOFF_SECONDS shl doublings).coerceAtMost(MAX_BACKOFF_SECONDS)
        }
    }
}
