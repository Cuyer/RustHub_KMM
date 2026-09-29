package pl.cuyer.rusthub.util

import android.os.Handler
import android.os.Looper

/**
 * Keeps the main thread alive through `RemoteServiceException$CannotDeliverBroadcastException`.
 *
 * The app never throws it. When ActivityManager cannot hand a broadcast to a receiver
 * registered at runtime, because the cached process is frozen (the Android 12/13 freezer, or
 * the OEM ones on Realme, OPPO, OnePlus and vivo), it asks the process to crash, and
 * ActivityThread throws on the main looper once the process thaws. No app frame is in the
 * trace, and it arrives the moment the user returns to the app. The receivers belong to SDKs
 * (Play in-app updates, Play Billing, Mobile Ads), not to RustHub, so there is no registration
 * of ours to move. The broadcast is already lost by then, and crashing does not bring it back.
 *
 * [install] re-enters [Looper.loop] from the front of the main queue and restarts it after
 * this one exception, which is still filed as a non-fatal so its volume stays visible. Any
 * other throwable is rethrown as-is, so every other main-thread crash still reaches
 * Crashlytics with its own stack trace.
 */
object BroadcastDeliveryCrashGuard {

    /** Call once, from `Application.onCreate`. */
    fun install() {
        Handler(Looper.getMainLooper()).postAtFrontOfQueue {
            while (true) {
                try {
                    Looper.loop()
                    // Only a quit ends loop(), and the main looper cannot quit, so this
                    // is unreachable; returning leaves the outer loop to fail as it would.
                    return@postAtFrontOfQueue
                } catch (throwable: Throwable) {
                    if (!throwable.isCannotDeliverBroadcast()) throw throwable
                    CrashReporter.recordException(throwable)
                }
            }
        }
    }

    // The class is hidden API, so it is matched by name. Android 11 and 12 throw the base
    // RemoteServiceException with the same message; 13 added the typed subclass.
    private fun Throwable.isCannotDeliverBroadcast(): Boolean =
        javaClass.name.startsWith(REMOTE_SERVICE_EXCEPTION) &&
            message == CANNOT_DELIVER_BROADCAST_MESSAGE

    private const val REMOTE_SERVICE_EXCEPTION = "android.app.RemoteServiceException"
    private const val CANNOT_DELIVER_BROADCAST_MESSAGE = "can't deliver broadcast"
}
