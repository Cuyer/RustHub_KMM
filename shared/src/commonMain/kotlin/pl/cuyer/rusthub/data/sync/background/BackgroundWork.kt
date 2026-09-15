package pl.cuyer.rusthub.data.sync.background

/**
 * One unit of deferrable sync work, written once for both platforms.
 *
 * The work only does the job and says whether it is finished. Scheduling, the
 * network constraint, retries with backoff and surviving process death belong
 * to the host: a WorkManager `CoroutineWorker` on Android
 * (`pl.cuyer.rusthub.work`), `IosBackgroundWorkRunner` on iOS. Before this was
 * shared, iOS carried its own copy of the monument sync and the two drifted.
 */
interface BackgroundWork {
    suspend fun run(): BackgroundWorkResult

    /**
     * Whether stored state says this work is owed, whatever a host queue
     * remembers. iOS asks once per launch: its queue is newer than the follow
     * changes older builds stored and never synced.
     */
    suspend fun hasPendingWork(): Boolean = false
}

/** Mirrors `ListenableWorker.Result.success()` and `retry()`. */
enum class BackgroundWorkResult {
    SUCCESS,
    RETRY,
}
