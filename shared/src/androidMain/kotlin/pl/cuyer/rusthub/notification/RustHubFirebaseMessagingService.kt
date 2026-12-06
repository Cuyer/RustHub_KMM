package pl.cuyer.rusthub.notification

import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import org.koin.android.ext.android.get
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import pl.cuyer.rusthub.domain.model.consoleServerDeepLink
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.util.toAnalyticsBundle

class RustHubFirebaseMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data.notificationType() ?: return
        val presenter = NotificationPresenter(this)
        presenter.createDefaultChannels()
        val posted = presenter.present(type, message.data)
        logPushReceived(
            AnalyticsEvent.PushReceived(
                type = type.name,
                displayed = posted && presenter.canDisplay(type),
            )
        )
    }

    /**
     * Posts the notification for [type]. False when the payload lacks a field the
     * notification needs, in which case nothing was posted.
     */
    private fun NotificationPresenter.present(
        type: NotificationType,
        data: Map<String, String>,
    ): Boolean {
        when (type) {
            NotificationType.RaidPresenceOnline,
            NotificationType.RaidPresenceOffline -> {
                val raidName = data["raidName"] ?: data["name"] ?: return false
                showRaidPresence(
                    raidName = raidName,
                    playerNames = data.parsePlayerNames(),
                    type = type,
                    presenceSummary = data.toPresenceSummary(),
                    deepLink = data.toRaidDeepLink(),
                )
            }
            NotificationType.Wipe,
            NotificationType.ForceWipe,
            NotificationType.ConsoleWipe -> {
                val alert = data.toWipeNotification(type) ?: return false
                show(alert.name, type, alert.timestamp, alert.deepLink, alert.minutes)
            }
        }
        return true
    }

    /**
     * `push_received`, paired with `push_opened` for a per-type open rate.
     *
     * Logged straight to the SDK rather than through Koin's `AppAnalytics`, with the same
     * parameter mapping. A high-priority push that starts the process runs this as a started
     * service, and firebase-messaging stops it as soon as [onMessageReceived] returns;
     * `onDestroy` then cancelled the coroutine that was still waiting for Koin, and the event
     * with it.
     */
    private fun logPushReceived(event: AnalyticsEvent.PushReceived) {
        FirebaseAnalytics.getInstance(applicationContext)
            .logEvent(event.name, event.params.toAnalyticsBundle())
    }

    /**
     * Fires in place of `onNewToken` because the manifest sets
     * `firebase_messaging_installation_id_enabled`. The two callbacks are
     * mutually exclusive — the SDK dispatches one or the other depending on
     * that flag — so there is nothing left listening for registration tokens.
     *
     * Waiting for Koin on [serviceScope] is safe here, unlike for a message:
     * firebase-messaging (25.1.3) delivers this callback over its in-process
     * binding to the service, which it never unbinds, so the service is not
     * stopped under a registration that is still running.
     */
    override fun onRegistered(installationId: String) {
        // Crashlytics shows this callback arrive on a process whose Application is the
        // framework base class rather than RustHubApplication. In that process nothing
        // ran onCreate, so Koin does not exist and registration can only be skipped.
        val app = application as? RustHubApplication ?: run {
            CrashReporter.recordException(
                IllegalStateException(
                    "onRegistered without RustHubApplication: ${application.javaClass.name}",
                ),
            )
            return
        }
        serviceScope.launch {
            app.koinReady.await()
            val registrationManager: MessagingRegistrationManager = get()
            val authDataSource: AuthDataSource = get()
            if (authDataSource.getUserOnce() != null) {
                registrationManager.registerInstallation(installationId)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    private fun Map<String, String>.toRaidDeepLink(): NotificationDeepLink? {
        val id = this["raidId"]?.takeIf { it.isNotBlank() } ?: return null
        return NotificationDeepLink.Raid(id)
    }

    private fun Map<String, String>.parsePlayerNames(): List<String> {
        val raw = this["playerNames"]
            ?: this["players"]
            ?: this["playerName"]
            ?: return emptyList()
        return parseJsonStringArray(raw) ?: raw.split(",")
            .map { it.trim().trim('"') }
            .filter { it.isNotBlank() }
    }

    private fun parseJsonStringArray(raw: String): List<String>? {
        return runCatching {
            Json.parseToJsonElement(raw)
                .jsonArray
                .mapNotNull { element ->
                    when (element) {
                        is JsonPrimitive -> element.contentOrNull
                        is JsonArray -> null
                        else -> null
                    }
                }
                .filter { it.isNotBlank() }
        }.getOrNull()
    }

    private fun Map<String, String>.toPresenceSummary(): RaidPresenceSummary {
        val onlineCount = this["onlineCount"]?.toIntOrNull() ?: 0
        val offlineCount = this["offlineCount"]?.toIntOrNull() ?: 0
        val playerCount = parsePlayerNames().size
        val totalCount = this["totalCount"]?.toIntOrNull()
            ?: (onlineCount + offlineCount).takeIf { it > 0 }
            ?: playerCount
        return RaidPresenceSummary(
            onlineCount = onlineCount,
            offlineCount = offlineCount,
            totalCount = totalCount,
        )
    }
}

/** The backend sends the enum name; matched leniently. Null for a type this build lacks. */
internal fun Map<String, String>.notificationType(): NotificationType? {
    val value = this["type"] ?: return null
    return NotificationType.entries.firstOrNull { it.name.normalizedType() == value.normalizedType() }
}

private fun String.normalizedType(): String = filter { it.isLetterOrDigit() }.lowercase()

/** What a wipe-style alert needs from the payload. */
internal data class WipeNotification(
    val name: String,
    val timestamp: String,
    val deepLink: NotificationDeepLink?,
    val minutes: Int? = null,
)

/**
 * Null when a field the notification needs is missing, so nothing is posted. Ids are
 * optional, as older backends omit them: a payload without one just opens the app.
 */
internal fun Map<String, String>.toWipeNotification(type: NotificationType): WipeNotification? {
    val name = this["name"] ?: return null
    val timestamp = this["timestamp"] ?: return null
    return when (type) {
        NotificationType.Wipe -> WipeNotification(
            name = name,
            timestamp = timestamp,
            deepLink = this["serverId"]?.toLongOrNull()?.let { NotificationDeepLink.Server(id = it, name = name) },
        )
        NotificationType.ConsoleWipe ->
            WipeNotification(name, timestamp, consoleServerDeepLink(this["consoleServerId"], name))
        // Topic broadcast, so there is no server or raid to target. `name` carries the
        // language-neutral time remaining; v2 adds `minutes` for a localized sentence. The
        // list is still a destination worth naming: force wipe is the one moment every
        // player is picking a server, and landing there puts the follow control in front
        // of them instead of dropping them on whatever screen they left the app on.
        NotificationType.ForceWipe ->
            WipeNotification(name, timestamp, NotificationDeepLink.Servers, this["minutes"]?.toIntOrNull())
        NotificationType.RaidPresenceOnline,
        NotificationType.RaidPresenceOffline -> null
    }
}
