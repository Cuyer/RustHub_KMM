package pl.cuyer.rusthub.util

expect class UserSyncScheduler {
    fun schedule()

    /**
     * Drops a queued or running sync. Called on sign-out: the work is kept by
     * the host until it succeeds, and a signed-out device owes none.
     */
    fun cancel()
}
