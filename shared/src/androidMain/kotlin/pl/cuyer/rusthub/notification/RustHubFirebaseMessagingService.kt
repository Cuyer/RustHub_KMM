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
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.util.MessagingTokenManager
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
        when (type) {
            NotificationType.RaidPresenceOnline,
            NotificationType.RaidPresenceOffline -> {
                val raidName = message.data["raidName"] ?: message.data["name"] ?: return
                presenter.showRaidPresence(
                    raidName = raidName,
                    playerNames = message.data.parsePlayerNames(),
                    type = type,
                    presenceSummary = message.data.toPresenceSummary(),
                )
            }
            NotificationType.MapWipe,
            NotificationType.Wipe -> {
                val name = message.data["name"] ?: return
                val timestamp = message.data["timestamp"] ?: return
                presenter.show(name, type, timestamp)
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val app = application as RustHubApplication
        serviceScope.launch {
            app.koinReady.await()
            val tokenManager: MessagingTokenManager = get()
            val authDataSource: AuthDataSource = get()
            if (authDataSource.getUserOnce() != null) {
                tokenManager.registerToken(token)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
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
