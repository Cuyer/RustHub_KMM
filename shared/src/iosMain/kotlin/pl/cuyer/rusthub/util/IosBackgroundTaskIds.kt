package pl.cuyer.rusthub.util

/**
 * The BGTask identifiers. They must match `BGTaskSchedulerPermittedIdentifiers`
 * in `iosApp/iosApp/Info.plist`; iOS refuses to submit or launch any other.
 *
 * Two serve the whole background queue (`pl.cuyer.rusthub.work`): iOS keeps one
 * pending refresh request per app, so the identifier per job these replaced
 * could never all be scheduled at once. Add a queue kind, not an identifier.
 */
object IosBackgroundTaskIds {
    const val REFRESH = "pl.cuyer.rusthub.backgroundRefresh"
    const val PROCESSING = "pl.cuyer.rusthub.backgroundProcessing"
}
