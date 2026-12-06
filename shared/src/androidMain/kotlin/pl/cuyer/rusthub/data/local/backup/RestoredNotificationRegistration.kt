package pl.cuyer.rusthub.data.local.backup

import com.google.firebase.installations.FirebaseInstallations
import com.google.firebase.messaging.FirebaseMessaging
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.tasks.await
import pl.cuyer.rusthub.data.network.notification.model.FcmInstallationRequest
import pl.cuyer.rusthub.domain.model.FcmTopic

internal interface RestoredMessagingInstallation {
    suspend fun installationId(): String
    suspend fun setTopic(topic: String, enabled: Boolean)
}

/** Fresh installation state only. Await delivery setup before the backup process can exit. */
internal class RestoredNotificationRegistration(
    private val client: HttpClient,
    private val installation: RestoredMessagingInstallation = FirebaseRestoredMessagingInstallation(),
) {
    suspend fun register(accessToken: String) = client.post("fcm/installation") {
        bearerAuth(accessToken)
        setBody(FcmInstallationRequest(installation.installationId()))
    }.status

    suspend fun restoreTopics(enabled: Boolean) {
        FcmTopic.membershipFor(enabled).forEach { (topic, member) -> installation.setTopic(topic, member) }
    }
}

private class FirebaseRestoredMessagingInstallation : RestoredMessagingInstallation {
    override suspend fun installationId(): String {
        // FID mode rejects getToken(). Register with the FID-native API instead.
        FirebaseMessaging.getInstance().register().await()
        return FirebaseInstallations.getInstance().id.await()
    }

    override suspend fun setTopic(topic: String, enabled: Boolean) {
        val messaging = FirebaseMessaging.getInstance()
        if (enabled) messaging.subscribeToTopic(topic).await()
        else messaging.unsubscribeFromTopic(topic).await()
    }
}
