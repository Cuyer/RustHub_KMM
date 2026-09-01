package pl.cuyer.rusthub.util

import android.app.Activity
import android.app.Application
import android.content.MutableContextWrapper
import android.os.Bundle
import java.lang.ref.WeakReference

class ActivityProvider(
    private val application: Application
) : Application.ActivityLifecycleCallbacks {
    private var activityRef: WeakReference<Activity>? = null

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

    fun currentActivity(): Activity? = activityRef?.get()

    private fun track(activity: Activity) {
        activityRef = WeakReference(activity)
        credentialContext.baseContext = activity
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        track(activity)
    }

    override fun onActivityStarted(activity: Activity) {
        track(activity)
    }

    override fun onActivityResumed(activity: Activity) {
        track(activity)
    }

    override fun onActivityPaused(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {
        // On a configuration change the replacement rebases the wrapper in
        // onActivityCreated immediately after this, so the application fallback
        // is not observable. Any other destroy is a real teardown.
        if (currentActivity() === activity) {
            activityRef = null
            credentialContext.baseContext = application
        }
    }
}
