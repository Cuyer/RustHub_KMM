package pl.cuyer.rusthub.android

import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import kotlin.time.Duration.Companion.minutes

/**
 * Keeps the Analytics session open while this [Lifecycle] is resumed, by logging
 * [AnalyticsEvent.SessionKeepalive] about every 20 minutes. Suspends until the calling scope
 * is cancelled.
 *
 * Automatic screen reporting is off, and with it off little of what happens while the app
 * sits on one screen refreshes the SDK's session clock: a destination change's `screen_view`
 * does, banner impressions every half-minute do not. After half an hour on one screen the
 * next pause and resume — a rotation, an ad or the purchase sheet closing — started a second
 * `session_start` in the middle of the visit.
 *
 * `extend_session` also starts a session when none is active, which is why this runs only
 * while the Activity is resumed, and nothing in the background ever sends it.
 */
@MainThread
internal suspend fun Lifecycle.keepAnalyticsSessionAlive(analytics: AppAnalytics) {
    repeatOnLifecycle(Lifecycle.State.RESUMED) {
        if (lastKeepAliveAt == 0L) lastKeepAliveAt = SystemClock.elapsedRealtime()
        while (true) {
            val sinceLast = SystemClock.elapsedRealtime() - lastKeepAliveAt
            // Not positive when the interval ran out while the app was away: the keep-alive
            // then goes out as soon as the Activity is back in front.
            delay(KEEP_ALIVE_INTERVAL.inWholeMilliseconds - sinceLast)
            analytics.log(AnalyticsEvent.SessionKeepalive)
            lastKeepAliveAt = SystemClock.elapsedRealtime()
        }
    }
}

/** Well inside the SDK's default 30-minute session timeout, which this app does not change. */
private val KEEP_ALIVE_INTERVAL = 20.minutes

/**
 * When the last keep-alive went out, on the elapsed-realtime clock; 0 until the first resume.
 *
 * Kept for the process, not per Activity: a recreated MainActivity (rotation, dark mode, a
 * language switch) or a pause for an ad would otherwise restart the countdown, and a
 * countdown that restarts at every rotation can still let the session time out. Only touched
 * on the main thread.
 */
private var lastKeepAliveAt = 0L
