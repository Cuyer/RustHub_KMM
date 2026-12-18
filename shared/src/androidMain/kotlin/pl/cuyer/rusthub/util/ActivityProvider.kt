package pl.cuyer.rusthub.util

import android.app.Activity
import android.app.Application
import android.content.MutableContextWrapper
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference

/**
 * The app's own Activity, for the few services that are asked to show UI from
 * a place that has none: a ViewModel event, a coordinator, a Koin single.
 *
 * Two patterns share this codebase, on purpose, and the rule between them is:
 *  * A flow the USER starts on a screen gets the Activity from that screen
 *    (`rememberPlatformActivity()`, i.e. `LocalActivity`) and passes it down —
 *    purchases, sign-in sheets, the consent form, the update flow. That
 *    Activity is by construction resumed and the app's own.
 *  * A flow that starts OFF screen (the rating ask fired from a ViewModel's
 *    `onCleared`, a share or a link opened from an event, a consent status
 *    read) asks here, and has to accept that the answer may be null.
 *
 * Registered from `Application.onCreate`, before any Activity exists, so no
 * lifecycle callback is missed. Two things the naive lifecycle-callback
 * pattern gets wrong are handled here (audited 2026-09-02):
 *  * **Only the app's own Activities count.** `ActivityLifecycleCallbacks`
 *    fires for every Activity in the process: Google Mobile Ads' `AdActivity`
 *    while a rewarded ad plays, Play Billing's proxy Activity during a
 *    purchase, VK ID's sign-in Activity, the OSS licences screen. Tracking one
 *    of those made it "the current Activity", so a review dialog, a share
 *    sheet or the Credential Manager sheet could be attached to an Activity
 *    that finishes moments later and takes the UI with it. Foreign Activities
 *    are ignored: while one is in front the app's own is still what a caller
 *    gets, and that one is paused, which [resumedActivity] reports.
 *  * **Current is not in front.** Nothing used to clear the reference on
 *    pause or stop, so a backgrounded app still handed out its stopped
 *    Activity; `startActivity` from it is a background activity start (blocked
 *    since Android 10) and Play's review flow shows nothing on it. Callers that
 *    put something on screen use [resumedActivity]; [currentActivity] keeps
 *    the old meaning (created and not destroyed) for callers that only need a
 *    Context, such as a `startActivity` that is allowed to fail quietly.
 */
class ActivityProvider(
    private val application: Application
) : Application.ActivityLifecycleCallbacks {
    // Written from the main thread's lifecycle callbacks, read from any
    // thread: a MutableStateFlow publishes each write, and update {} makes the
    // conditional clears in the pause and destroy callbacks single steps.
    private val activityRef = MutableStateFlow<WeakReference<Activity>?>(null)
    private val resumedRef = MutableStateFlow<WeakReference<Activity>?>(null)

    /**
     * Context for APIs whose UI outlives a single activity instance — Credential
     * Manager above all, whose sign-in sheet stays up across a rotation. Passing
     * the wrapper instead of the raw activity lets [track] rebase it on the
     * replacement, so an in-flight operation keeps a live context instead of an
     * orphaned one. Falls back to the application so it never pins a dead
     * activity: unlike [activityRef], the base context is a hard reference.
     */
    val credentialContext = MutableContextWrapper(application)

    init {
        application.registerActivityLifecycleCallbacks(this)
    }

    /** The app's own newest Activity that has not been destroyed, or null. */
    fun currentActivity(): Activity? = activityRef.value?.get()

    /**
     * The app's own Activity that is in front right now (resumed), or null:
     * the app is in the background, or a foreign Activity (an ad, a purchase
     * sheet, a sign-in) is covering it. The one to hand anything that must be
     * SEEN.
     */
    fun resumedActivity(): Activity? = resumedRef.value?.get()
        ?.takeUnless { it.isFinishing || it.isDestroyed }

    /**
     * [resumedActivity], once there is one, or null after [timeoutMillis].
     *
     * For a flow that continues after a foreign Activity hands control back:
     * Play's fix-it dialog reports its result before its own Activity has
     * finished and ours has resumed, so asking [resumedActivity] at that
     * moment finds nothing in front.
     */
    suspend fun awaitResumedActivity(timeoutMillis: Long): Activity? =
        withTimeoutOrNull(timeoutMillis) {
            resumedRef
                .map { ref -> ref?.get()?.takeUnless { it.isFinishing || it.isDestroyed } }
                .filterNotNull()
                .first()
        }

    private fun isOurs(activity: Activity): Boolean =
        activity.javaClass.name.startsWith(HOST_PACKAGE)

    private fun track(activity: Activity) {
        activityRef.update { WeakReference(activity) }
        credentialContext.baseContext = activity
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (isOurs(activity)) track(activity)
    }

    override fun onActivityStarted(activity: Activity) {
        if (isOurs(activity)) track(activity)
    }

    override fun onActivityResumed(activity: Activity) {
        if (!isOurs(activity)) return
        track(activity)
        resumedRef.update { WeakReference(activity) }
    }

    override fun onActivityPaused(activity: Activity) {
        resumedRef.update { if (it?.get() === activity) null else it }
    }

    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {
        resumedRef.update { if (it?.get() === activity) null else it }
        // On a configuration change the replacement rebases the wrapper in
        // onActivityCreated immediately after this, so the application fallback
        // is not observable. Any other destroy is a real teardown.
        if (currentActivity() === activity) {
            activityRef.update { null }
            credentialContext.baseContext = application
        }
    }

    private companion object {
        /** Every Activity this app declares lives under it; the SDKs' do not. */
        const val HOST_PACKAGE = "pl.cuyer.rusthub"
    }
}
