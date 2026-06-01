package pl.cuyer.rusthub.util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGProcessingTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.dateWithTimeIntervalSinceNow

actual class MonumentsScheduler {
    @OptIn(ExperimentalForeignApi::class)
    actual fun schedule() {
        val request = BGAppRefreshTaskRequest(IosBackgroundTaskIds.MONUMENTS_REFRESH).apply {
            setEarliestBeginDate(NSDate.dateWithTimeIntervalSinceNow(SEVEN_DAYS_SECONDS))
        }
        submit(request, label = "monumentsRefresh")
    }

    @OptIn(ExperimentalForeignApi::class)
    actual fun startNow() {
        val request = BGProcessingTaskRequest(IosBackgroundTaskIds.MONUMENTS_PROCESSING).apply {
            setRequiresNetworkConnectivity(true)
        }
        submit(request, label = "monumentsProcessing")
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun submit(request: platform.BackgroundTasks.BGTaskRequest, label: String) {
        memScoped {
            val errVar = alloc<ObjCObjectVar<NSError?>>()
            BGTaskScheduler.sharedScheduler.submitTaskRequest(request, errVar.ptr)
            errVar.value?.let {
                CrashReporter.log("BGTask submit failed: $label ${it.localizedDescription}")
            }
        }
    }

    private companion object {
        const val SEVEN_DAYS_SECONDS: Double = 7.0 * 24.0 * 60.0 * 60.0
    }
}
