package pl.cuyer.rusthub.notification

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
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.NotificationPresenter

class RustHubFirebaseMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data["type"]?.let { value ->
            NotificationType.entries.firstOrNull {
                it.name.normalizedType() == value.normalizedType()
            }
        } ?: return
        val presenter = NotificationPresenter(this)
        presenter.createDefaultChannels()
        // Paired with `push_opened` to give a per-type open rate. Deferred
        // onto serviceScope because a push can arrive before Koin is ready on
        // a cold start — same pattern as onNewToken below.
        val app = application as RustHubApplication
        serviceScope.launch {
            app.koinReady.await()
            get<AppAnalytics>().log(AnalyticsEvent.PushReceived(type.name))
        }
        when (type) {
            NotificationType.RaidPresenceOnline,
            NotificationType.RaidPresenceOffline -> {
                val raidName = message.data["raidName"] ?: message.data["name"] ?: return
                presenter.showRaidPresence(
                    raidName = raidName,
                    playerNames = message.data.parsePlayerNames(),
                    type = type,
                    presenceSummary = message.data.toPresenceSummary(),
                    deepLink = message.data.toRaidDeepLink(),
                )
            }
            NotificationType.MapWipe,
            NotificationType.Wipe -> {
                val name = message.data["name"] ?: return
                val timestamp = message.data["timestamp"] ?: return
                presenter.show(name, type, timestamp, message.data.toServerDeepLink(name))
            }
            NotificationType.ForceWipe -> {
                // Topic broadcast, so there is no server or raid to target.
                // `name` carries the human-readable time remaining. The list is
                // still a destination worth naming: force wipe is the one
                // moment every player is picking a server, and landing there
                // puts the follow control in front of them instead of dropping
                // them on whatever screen they left the app on.
                val remaining = message.data["name"] ?: return
                val timestamp = message.data["timestamp"] ?: return
                presenter.show(remaining, type, timestamp, NotificationDeepLink.Servers)
            }
        }
    }

    /**
     * Fires in place of `onNewToken` because the manifest sets
     * `firebase_messaging_installation_id_enabled`. The two callbacks are
     * mutually exclusive — the SDK dispatches one or the other depending on
     * that flag — so there is nothing left listening for registration tokens.
     */
    override fun onRegistered(installationId: String) {
        val app = application as RustHubApplication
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

    /**
     * Both keys are optional: older backends omit them, and a payload without
     * one degrades to the previous behaviour of just opening the app.
     */
    private fun Map<String, String>.toServerDeepLink(name: String): NotificationDeepLink? {
        val id = this["serverId"]?.toLongOrNull() ?: return null
        return NotificationDeepLink.Server(id = id, name = name)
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

    private fun String.normalizedType(): String =
        filter { it.isLetterOrDigit() }.lowercase()
}
