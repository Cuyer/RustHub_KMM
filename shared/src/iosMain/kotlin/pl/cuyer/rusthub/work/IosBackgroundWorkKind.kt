package pl.cuyer.rusthub.work

import pl.cuyer.rusthub.data.sync.background.BackgroundWork

/**
 * Every kind of background work iOS runs, scheduled the way the matching Android
 * request is. All of them need the network, as every Android request here does
 * (`NetworkType.CONNECTED`).
 *
 * The names are queue keys on disk: renaming a kind orphans its queued run.
 * There is no purchase sync: under RevenueCat nothing can queue one.
 */
enum class IosBackgroundWorkKind(
    /** `ExistingWorkPolicy.REPLACE` (true) or `KEEP` (false) for a one-time enqueue. */
    val replacesQueuedRun: Boolean,
    /** Period of the repeating schedule, for the kinds that have one. */
    val periodSeconds: Long? = null,
) {
    /** `SyncScheduler`: follow bookmarks queued while the request could not go through. */
    FAVOURITE_SYNC(replacesQueuedRun = true),

    /** `SubscriptionSyncScheduler`: the wipe-alert half of a follow, queued the same way. */
    SUBSCRIPTION_SYNC(replacesQueuedRun = true),

    /** Account raid snapshot refresh and local reminder reconciliation. */
    RAID_REMINDERS(replacesQueuedRun = false),

    /** `UserSyncScheduler`: a user refresh that failed. */
    USER_SYNC(replacesQueuedRun = true),

    /** `MessagingTokenScheduler`: a registration retry, and the 30-day re-check. */
    MESSAGING_REGISTRATION(replacesQueuedRun = false, periodSeconds = 30L * DAY_SECONDS),

    /** `MonumentsScheduler`: the catalogue sync, now and every 7 days. */
    MONUMENTS_SYNC(replacesQueuedRun = true, periodSeconds = 7L * DAY_SECONDS),

    /** `ElectricityPlanSyncScheduler`: plan sync after edits, on open and at start. */
    ELECTRICITY_PLAN_SYNC(replacesQueuedRun = true),
}

private const val DAY_SECONDS = 24L * 60L * 60L

/**
 * Builds the shared work for a kind when it is about to run, so starting the
 * queue at launch resolves no repository, database or HTTP client.
 */
fun interface IosBackgroundWorkProvider {
    fun work(kind: IosBackgroundWorkKind): BackgroundWork
}
