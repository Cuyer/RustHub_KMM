package pl.cuyer.rusthub.work

import io.github.aakira.napier.Napier
import org.koin.mp.KoinPlatformTools
import platform.BackgroundTasks.BGTaskScheduler
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.IosBackgroundTaskIds

/**
 * Swift's way into background work: `iOSApp.init` calls [register] once, right
 * after Koin starts.
 *
 * iOS launches an app for a background task only when three things hold: the
 * identifier is in Info.plist's `BGTaskSchedulerPermittedIdentifiers`, the
 * matching `UIBackgroundModes` entry (`fetch`, `processing`) is present, and a
 * handler was registered before launch finished. None of the three held before,
 * so every request the old schedulers submitted was refused.
 */
object IosBackgroundTasks {
    private var registered = false

    fun register() {
        // Registering an identifier a second time kills the app.
        if (registered) return
        registered = true
        val identifiers = listOf(IosBackgroundTaskIds.REFRESH, IosBackgroundTaskIds.PROCESSING)
        val refused = identifiers.filterNot { id ->
            BGTaskScheduler.sharedScheduler.registerForTaskWithIdentifier(
                identifier = id,
                usingQueue = null,
            ) { task ->
                if (task != null) runner().runSystemTask(task)
            }
        }
        if (refused.isEmpty()) {
            Napier.i { "BGTask handlers registered: $identifiers" }
        } else {
            val message = "BGTask $refused missing from BGTaskSchedulerPermittedIdentifiers"
            Napier.w { message }
            CrashReporter.log(message)
        }
        runner().start()
    }

    private fun runner(): IosBackgroundWorkRunner = KoinPlatformTools.defaultContext().get().get()
}
