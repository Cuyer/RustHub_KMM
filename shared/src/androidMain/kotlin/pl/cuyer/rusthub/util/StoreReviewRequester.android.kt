package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewException
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Google Play's In-App Review flow, exactly as the guide lays it out
 * (developer.android.com/guide/playcore/in-app-review/kotlin-java, 2026-09-02):
 * `ReviewManagerFactory.create(context)`, `requestReviewFlow()` for a
 * `ReviewInfo`, then `launchReviewFlow(activity, reviewInfo)` — here through
 * review-ktx's suspending twins `requestReview()` / `launchReview()`.
 *
 * Contexts, and why there are two:
 *  * The manager takes the APPLICATION context. The requester is a Koin single
 *    that outlives every screen and is asked from a ViewModel's `onCleared`,
 *    so pinning an Activity in it would leak the one being torn down.
 *  * `launchReviewFlow` needs the Activity that is on screen NOW. It is read
 *    from [ActivityProvider] at launch time, on the main thread, and read
 *    AGAIN after the network round trip for the `ReviewInfo`, because the one
 *    that was current before it may have been rotated away or finished in the
 *    meantime. No live, non-finishing Activity means no prompt this time — the
 *    app is in the background, and the goodwill is spent either way.
 *
 * The guide: request the `ReviewInfo` "only once you are certain that your app
 * will launch the in-app review flow" (it is valid for a limited time), which is
 * the case by the time the coordinator calls this; "the API does not indicate
 * whether the user reviewed or not, or even whether the review dialog was
 * shown"; and on an error "do not inform the user or change your app's normal
 * user flow". So every failure here is a log line. A sideloaded or debug
 * install shows nothing: the flow needs an app installed from Play (an internal
 * test track will do, and then quota does not apply).
 */
actual class StoreReviewRequester(
    context: Context,
    private val activityProvider: ActivityProvider,
) {
    private val appContext: Context = context.applicationContext
    private val manager: ReviewManager by lazy {
        ReviewManagerFactory.create(appContext)
    }

    actual suspend fun request() {
        // A screenshot or profile run must never get the Play review card over
        // its journey (the same AutomationFlags gate the consent form honours).
        if (AutomationFlags.isAutomatedRun(appContext)) {
            Napier.d("in-app review skipped: automated run")
            return
        }
        withContext(Dispatchers.Main.immediate) {
            if (liveActivity() == null) {
                Napier.d("in-app review skipped: no activity of ours in front")
                return@withContext
            }
            val finished = withTimeoutOrNull(BUDGET_MS) {
                try {
                    val reviewInfo = manager.requestReview()
                    val activity = liveActivity()
                    if (activity == null) {
                        Napier.d("in-app review skipped: activity gone during the request")
                        return@withTimeoutOrNull true
                    }
                    manager.launchReview(activity, reviewInfo)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: ReviewException) {
                    Napier.d("in-app review unavailable: error code ${error.errorCode}")
                } catch (error: Exception) {
                    Napier.d("in-app review unavailable: ${error.message}")
                }
                true
            }
            if (finished == null) Napier.d("in-app review gave up after ${BUDGET_MS} ms")
        }
    }

    // Resumed, not merely alive: the card has to be SEEN, and an Activity that
    // is paused behind an ad or stopped in the background shows nothing.
    private fun liveActivity() = activityProvider.resumedActivity()

    private companion object {
        /**
         * The whole budget for the request round trip and the launch. A
         * ceiling rather than a deadline: Play answers in well under a second
         * when it answers at all, and a coroutine left hanging on a stalled
         * Play Services is worse than one prompt fewer. withTimeoutOrNull
         * cancels our wait, not Play's task, which is fine either way.
         */
        const val BUDGET_MS = 5_000L
    }
}
