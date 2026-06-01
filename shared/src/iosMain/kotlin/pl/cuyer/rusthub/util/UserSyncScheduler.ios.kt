package pl.cuyer.rusthub.util

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.BackgroundTasks.BGAppRefreshTaskRequest
import platform.BackgroundTasks.BGTaskScheduler
import platform.Foundation.NSError

actual class UserSyncScheduler {
    @OptIn(ExperimentalForeignApi::class)
    actual fun schedule() {
        val request = BGAppRefreshTaskRequest(IosBackgroundTaskIds.USER_SYNC)
        memScoped {
            val errVar = alloc<ObjCObjectVar<NSError?>>()
            BGTaskScheduler.sharedScheduler.submitTaskRequest(request, errVar.ptr)
            errVar.value?.let {
                CrashReporter.log("BGTask submit failed: userSync ${it.localizedDescription}")
            }
        }
    }
}
