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

actual class SyncScheduler {
    @OptIn(ExperimentalForeignApi::class)
    actual fun schedule(serverId: Long) {
        val request = BGAppRefreshTaskRequest(IosBackgroundTaskIds.FAVOURITE_SYNC)
        memScoped {
            val errVar = alloc<ObjCObjectVar<NSError?>>()
            BGTaskScheduler.sharedScheduler.submitTaskRequest(request, errVar.ptr)
            errVar.value?.let {
                CrashReporter.log("BGTask submit failed: favouriteSync ${it.localizedDescription}")
            }
        }
    }
}
