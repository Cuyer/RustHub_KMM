package pl.cuyer.rusthub.android

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.withResumed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.NotificationPresenter

/**
 * Reads notification taps and `rusthub://open/...` links out of [MainActivity]'s intents,
 * so that each one is routed once and counted as at most one `push_opened`.
 *
 * Android hands an Activity its launch intent again whenever it recreates it: on a
 * configuration change (rotation, dark mode, a language switch) and when a task comes back
 * from Recents after its process was killed. Reading the intent in every `onCreate`
 * replayed the link — a rotation after a Servers notification went back to the list and
 * closed the server the user had opened from it — and a return from Recents logged the same
 * open again. `Intent.removeExtra` did not prevent that: it changes this process's copy of
 * the intent, never the one the system keeps and hands back.
 *
 * So an intent is read when it arrives and never again. A recreated Activity reads nothing
 * from its intent and takes from the saved state whatever was still waiting: a link
 * `NavigationRoot` had not routed yet (the splash screen can still be up), an open not yet
 * logged.
 */
internal class NotificationIntentHandler(private val activity: ComponentActivity) {

    /** Handed to `NavigationRoot`, which routes the link and sets this back to null. */
    val deepLinks = MutableStateFlow<NotificationDeepLink?>(null)

    /** Opens read from an intent and not logged yet; see [logOpensWhenResumed]. */
    private val pendingOpens = MutableStateFlow<List<AnalyticsEvent.PushOpened>>(emptyList())

    /** From `onCreate`, after `super.onCreate`. */
    fun onCreate(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            consume(activity.intent)
        } else {
            restore(savedInstanceState)
        }
    }

    /**
     * From `onNewIntent`. MainActivity is `singleTop`, so a tap that finds it running arrives
     * here instead of starting another copy.
     */
    fun onNewIntent(intent: Intent) {
        activity.intent = intent
        consume(intent)
    }

    fun onSaveInstanceState(outState: Bundle) {
        deepLinks.value?.let { link ->
            outState.putString(KEY_LINK_PATH, link.path)
            (link as? NotificationDeepLink.Server)?.name?.let {
                outState.putString(KEY_LINK_NAME, it)
            }
        }
        val opens = pendingOpens.value
        if (opens.isNotEmpty()) {
            outState.putStringArrayList(KEY_OPEN_TYPES, ArrayList(opens.map { it.type }))
            outState.putBooleanArray(
                KEY_OPEN_HAD_LINK,
                opens.map { it.hadDeepLink }.toBooleanArray(),
            )
        }
    }

    /**
     * Logs each open once, and only while the Activity is resumed. Suspends until the calling
     * scope is cancelled.
     *
     * A tap reaches `onCreate` or `onNewIntent` before `onResume`. Logged there, an open that
     * brought the app back after more than the session timeout reached the SDK while it still
     * counted the app as in the background, and went out without a session id. Once the
     * lifecycle reports resumed the SDK has already been told about the resume, so the open
     * lands in the session that resume started.
     */
    suspend fun logOpensWhenResumed(analytics: AppAnalytics) {
        pendingOpens.collect { opens ->
            if (opens.isEmpty()) return@collect
            activity.lifecycle.withResumed {
                pendingOpens.getAndUpdate { emptyList() }.forEach { analytics.log(it) }
            }
        }
    }

    /**
     * `push_opened` is queued even when there is no deep link so the open rate stays
     * comparable across payloads that predate the deep-link keys.
     */
    private fun consume(intent: Intent) {
        // Recents relaunching a task whose Activity is gone (after a reboot, say) replays the
        // intent that first opened it; that tap was handled when it happened.
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        val type = intent.getStringExtra(NotificationPresenter.EXTRA_NOTIFICATION_TYPE)
        if (intent.data == null && type == null) return
        val link = intent.data?.toNotificationDeepLink()

        link?.let { deepLinks.value = it }
        type?.let {
            val open = AnalyticsEvent.PushOpened(type = it, hadDeepLink = link != null)
            pendingOpens.update { opens -> opens + open }
        }
        // Taken: nothing that reads the intent later should find the tap on it again.
        activity.intent = Intent(intent).apply {
            data = null
            removeExtra(NotificationPresenter.EXTRA_NOTIFICATION_TYPE)
        }
    }

    private fun restore(savedInstanceState: Bundle) {
        savedInstanceState.getString(KEY_LINK_PATH)?.let { path ->
            deepLinks.value = NotificationDeepLink.fromPathSegments(
                segments = path.split('/'),
                name = savedInstanceState.getString(KEY_LINK_NAME),
            )
        }
        val types = savedInstanceState.getStringArrayList(KEY_OPEN_TYPES).orEmpty()
        val hadLinks = savedInstanceState.getBooleanArray(KEY_OPEN_HAD_LINK) ?: BooleanArray(0)
        pendingOpens.value = types.zip(hadLinks.asList()) { type, hadDeepLink ->
            AnalyticsEvent.PushOpened(type = type, hadDeepLink = hadDeepLink)
        }
    }

    private fun Uri.toNotificationDeepLink(): NotificationDeepLink? {
        if (scheme != NotificationDeepLink.SCHEME || host != NotificationDeepLink.HOST) {
            return null
        }
        return NotificationDeepLink.fromPathSegments(
            segments = pathSegments.orEmpty(),
            name = getQueryParameter(NotificationDeepLink.QUERY_NAME),
        )
    }

    private companion object {
        const val KEY_LINK_PATH = "rusthub.notification.pending_link_path"
        const val KEY_LINK_NAME = "rusthub.notification.pending_link_name"
        const val KEY_OPEN_TYPES = "rusthub.notification.pending_open_types"
        const val KEY_OPEN_HAD_LINK = "rusthub.notification.pending_open_had_link"
    }
}
