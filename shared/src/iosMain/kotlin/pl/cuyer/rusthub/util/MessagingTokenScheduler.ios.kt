package pl.cuyer.rusthub.util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.dateWithTimeIntervalSinceNow

actual class MessagingTokenScheduler : MessagingTokenRegistrationScheduler {
    @OptIn(ExperimentalForeignApi::class)
    actual override fun schedule() {
        val request = BGAppRefreshTaskRequest(IosBackgroundTaskIds.MESSAGING_TOKEN).apply {
            setEarliestBeginDate(NSDate.dateWithTimeIntervalSinceNow(THIRTY_DAYS_SECONDS))
        }
        submit(request, label = "messagingToken")
    }

    @OptIn(ExperimentalForeignApi::class)
    actual override fun scheduleRetry() {
        val request = BGAppRefreshTaskRequest(IosBackgroundTaskIds.MESSAGING_TOKEN_RETRY).apply {
            setEarliestBeginDate(NSDate.dateWithTimeIntervalSinceNow(RETRY_BACKOFF_SECONDS))
        }
        submit(request, label = "messagingTokenRetry")
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun submit(request: BGAppRefreshTaskRequest, label: String) {
        memScoped {
            val errVar = alloc<ObjCObjectVar<NSError?>>()
            BGTaskScheduler.sharedScheduler.submitTaskRequest(request, errVar.ptr)
            errVar.value?.let {
                CrashReporter.log("BGTask submit failed: $label ${it.localizedDescription}")
            }
        }
    }

    private companion object {
        const val THIRTY_DAYS_SECONDS: Double = 30.0 * 24.0 * 60.0 * 60.0
        const val RETRY_BACKOFF_SECONDS: Double = 30.0
    }
}
