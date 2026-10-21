package pl.cuyer.rusthub.util

import android.os.Handler
import android.os.Looper

/**
 * Keeps the main thread alive through framework/SDK failures that throw on the main
 * looper with no app frame to fix.
 *
 * [install] re-enters [Looper.loop] from the front of the main queue and restarts it
 * after each tolerated failure, which is still filed as a non-fatal so its volume stays
 * visible. Any other throwable is rethrown as-is, so every other main-thread crash still
 * reaches Crashlytics with its own stack trace.
 *
 * Two signatures are tolerated, both matched by name because each involves types the app
 * cannot reference:
 *
 * 1. `RemoteServiceException$CannotDeliverBroadcastException`. The app never throws it.
 *    When ActivityManager cannot hand a broadcast to a receiver registered at runtime,
 *    because the cached process is frozen (the Android 12/13 freezer, or the OEM ones on
 *    Realme, OPPO, OnePlus and vivo), it asks the process to crash, and ActivityThread
 *    throws on the main looper once the process thaws. No app frame is in the trace, and
 *    it arrives the moment the user returns to the app. The receivers belong to SDKs
 *    (Play in-app updates, Play Billing, Mobile Ads), not to RustHub, so there is no
 *    registration of ours to move. The broadcast is already lost by then, and crashing
 *    does not bring it back. The class is hidden API; Android 11 and 12 throw the base
 *    RemoteServiceException with the same message, 13 added the typed subclass.
 *
 * 2. Glance's action trampoline started without its fill-in extras. Glance builds one
 *    PendingIntent template per lazy list and supplies the target intent per row as a
 *    fill-in; when the widget host rebuilds the RemoteViews between render and tap the
 *    fill-in is lost and `InvisibleActionTrampolineActivity.onCreate` rethrows from
 *    `launchTrampolineAction` ("List adapter activity trampoline invoked ..."). The tap
 *    is lost either way — without the guard the process dies with it. glance-appwidget
 *    1.3.0-alpha02 still throws here.
 */
object MainLooperCrashGuard {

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
                    if (!throwable.isTolerated()) throw throwable
                    CrashReporter.recordException(throwable)
                }
            }
        }
    }

    internal fun Throwable.isTolerated(): Boolean =
        isCannotDeliverBroadcast() || isGlanceTrampolineWithoutTarget()

    private fun Throwable.isCannotDeliverBroadcast(): Boolean =
        javaClass.name.startsWith(REMOTE_SERVICE_EXCEPTION) &&
            message == CANNOT_DELIVER_BROADCAST_MESSAGE

    private fun Throwable.isGlanceTrampolineWithoutTarget(): Boolean =
        generateSequence(this) { it.cause }.any {
            it is IllegalArgumentException &&
                it.message?.startsWith(GLANCE_TRAMPOLINE_MESSAGE) == true
        }

    private const val REMOTE_SERVICE_EXCEPTION = "android.app.RemoteServiceException"
    private const val CANNOT_DELIVER_BROADCAST_MESSAGE = "can't deliver broadcast"
    private const val GLANCE_TRAMPOLINE_MESSAGE = "List adapter activity trampoline invoked"
}
