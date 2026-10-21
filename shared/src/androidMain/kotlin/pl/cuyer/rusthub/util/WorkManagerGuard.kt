package pl.cuyer.rusthub.util

import android.content.Context
import androidx.work.Configuration
import androidx.work.WorkManager
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Keeps a missing `JobScheduler.forNamespace` from killing the process.
 *
 * WorkManager builds its `SystemJobScheduler` on the first `getInstance`/`initialize`,
 * and that constructor calls `JobScheduler.forNamespace` unguarded whenever the device
 * reports API 34+. Devices exist that report 34 but ship a `framework.jar` without the
 * method, so the first touch of WorkManager fails with `NoSuchMethodError` — and keeps
 * failing, because the half-built instance is never stored (upstream b/546131808, still
 * unguarded in work-runtime 2.12.0). The crashes this replaces came from both entry
 * points: `RustHubApplication.onCreate` and `BootCompletedReceiver` after a reboot.
 *
 * Once initialization has thrown a [LinkageError] no retry in this process can succeed,
 * so the failure is cached and every later call becomes a null no-op; the first one is
 * filed as a non-fatal so the volume stays visible. Work scheduled through here simply
 * does not run on such a device.
 */
object WorkManagerGuard {

    private val unavailable = AtomicBoolean(false)

    /** [WorkManager.getInstance], or null when this device's framework cannot run it. */
    fun getInstance(context: Context): WorkManager? {
        if (unavailable.get()) return null
        return try {
            WorkManager.getInstance(context)
        } catch (error: LinkageError) {
            markUnavailable(error)
            null
        }
    }

    /**
     * The startup init from `RustHubApplication.onCreate`: `getInstance` self-initializes
     * through the application's `Configuration.Provider`; the [IllegalStateException]
     * branch keeps the explicit [WorkManager.initialize] fallback that path was written
     * for. Both are guarded.
     */
    fun initialize(context: Context, configuration: Configuration) {
        if (unavailable.get()) return
        try {
            WorkManager.getInstance(context)
        } catch (_: IllegalStateException) {
            try {
                WorkManager.initialize(context, configuration)
            } catch (error: LinkageError) {
                markUnavailable(error)
            }
        } catch (error: LinkageError) {
            markUnavailable(error)
        }
    }

    private fun markUnavailable(error: LinkageError) {
        if (unavailable.compareAndSet(false, true)) {
            CrashReporter.recordException(error)
        }
    }

    internal fun resetForTesting() {
        unavailable.set(false)
    }
}
