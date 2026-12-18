package pl.cuyer.rusthub.util

/**
 * Queues `ElectricityPlanSyncWork` on the platform's background host (WorkManager on Android,
 * `IosBackgroundWorkRunner` on iOS). Every request replaces a queued one and needs a network.
 *
 * An interface rather than an expect class, so common tests can count requests.
 */
interface ElectricityPlanSyncScheduler {
    /** A sync 15 seconds after the latest call: a burst of edits makes one request. */
    fun schedule()

    /** A sync right away: the editor closed, the list opened, the app started. */
    fun syncNow()

    /** Drops a queued or running sync; the stored plans keep what they owe. */
    fun cancel()

    companion object {
        const val EDIT_DELAY_SECONDS = 15L
    }
}
