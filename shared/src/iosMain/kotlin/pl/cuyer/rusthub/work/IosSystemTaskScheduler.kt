package pl.cuyer.rusthub.work

import io.github.aakira.napier.Napier
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGProcessingTaskRequest
import platform.BackgroundTasks.BGTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.BackgroundTasks.BGTaskSchedulerErrorCodeUnavailable
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.dateWithTimeIntervalSince1970
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.IosBackgroundTaskIds

/**
 * Asks iOS for background time to run what the queue still owes.
 *
 * One refresh request and one processing request stand for the whole queue.
 * BGTaskScheduler.h allows "a total of 1 refresh task and 10 processing tasks
 * scheduled at any time", so the request per job these replaced could never all
 * be pending. The refresh request is a short, frequent window; the processing
 * request waits for the network and an idle device and gets minutes. Both run
 * the same drain, and both are replaced with the queue's earliest due time on
 * every change, or cancelled when nothing is owed.
 */
class IosSystemTaskScheduler {
    // Synchronous calls into the scheduler daemon: off the main thread, and one
    // at a time so a cancel and a submit never cross.
    private val serial = Dispatchers.Default.limitedParallelism(1)

    suspend fun request(nextDueAt: Long?, now: Long) = withContext(serial) {
        val scheduler = BGTaskScheduler.sharedScheduler
        if (nextDueAt == null) {
            scheduler.cancelTaskRequestWithIdentifier(IosBackgroundTaskIds.REFRESH)
            scheduler.cancelTaskRequestWithIdentifier(IosBackgroundTaskIds.PROCESSING)
            return@withContext
        }
        // Nil: no earlier limit, for work that is due already.
        val earliest = if (nextDueAt > now) {
            NSDate.dateWithTimeIntervalSince1970(nextDueAt.toDouble())
        } else {
            null
        }
        submit(
            BGAppRefreshTaskRequest(IosBackgroundTaskIds.REFRESH).apply {
                setEarliestBeginDate(earliest)
            }
        )
        submit(
            BGProcessingTaskRequest(IosBackgroundTaskIds.PROCESSING).apply {
                setEarliestBeginDate(earliest)
                setRequiresNetworkConnectivity(true)
            }
        )
    }

    @OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
    private fun submit(request: BGTaskRequest) {
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            if (BGTaskScheduler.sharedScheduler.submitTaskRequest(request, error.ptr)) {
                Napier.d {
                    "BGTask ${request.identifier} queued, earliest ${request.earliestBeginDate}"
                }
                return
            }
            val reason = error.value
            if (reason?.code == BGTaskSchedulerErrorCodeUnavailable) {
                // The Simulator, or Background App Refresh switched off. Expected;
                // the in-process queue still runs the work while the app is open.
                Napier.i {
                    "BGTask ${request.identifier} unavailable: ${reason?.localizedDescription}"
                }
            } else {
                val message = "BGTask submit failed: ${request.identifier} " +
                    "code=${reason?.code} ${reason?.localizedDescription}"
                Napier.w { message }
                CrashReporter.log(message)
            }
        }
    }
}
