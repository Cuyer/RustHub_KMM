package pl.cuyer.rusthub.data.local.backup

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.*

class RestoredNotificationRegistrationTest {
    @Test
    fun sendsDestinationFidWithTheNewSessionInsteadOfReusingDeviceState() = runBlocking<Unit> {
        var requestCount = 0
        val engine = MockEngine { request ->
            requestCount++
            assertEquals("/fcm/installation", request.url.encodedPath)
            assertEquals("Bearer newly-restored-jwt", request.headers[HttpHeaders.Authorization])
            assertEquals("""{"installationId":"new-device-fid"}""",
                (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
            respond("", HttpStatusCode.Created,
                headersOf(HttpHeaders.ContentType, "application/json"))
        }
        val client = client(engine)
        try {
            assertEquals(HttpStatusCode.Created,
                RestoredNotificationRegistration(client, Installation())
                    .register("newly-restored-jwt"))
            assertEquals(1, requestCount)
        } finally { client.close() }
    }

    @Test
    fun rejectedSessionIsReturnedToTheRuntimeForTypedKeyClearing() = runBlocking<Unit> {
        val client = client(MockEngine { respond("", HttpStatusCode.Unauthorized) })
        try {
            assertEquals(HttpStatusCode.Unauthorized,
                RestoredNotificationRegistration(client, Installation()).register("revoked-jwt"))
        } finally { client.close() }
    }

    @Test
    fun waitsForEveryTopicAndHonorsRestoredOptOut() = runBlocking<Unit> {
        val client = client(MockEngine { error("Topics use Firebase, not the backend") })
        val installation = Installation()
        try {
            val notifications = RestoredNotificationRegistration(client, installation)
            // Legacy topics are always left, so a restored install never gets both broadcasts.
            notifications.restoreTopics(false)
            assertEquals(
                listOf("force_wipe_24h" to false, "force_wipe_1h" to false, "force_wipe_24h_v2" to false, "force_wipe_1h_v2" to false),
                installation.topics,
            )
            installation.topics.clear()
            notifications.restoreTopics(true)
            assertEquals(
                listOf("force_wipe_24h" to false, "force_wipe_1h" to false, "force_wipe_24h_v2" to true, "force_wipe_1h_v2" to true),
                installation.topics,
            )
        } finally { client.close() }
    }

    private class Installation : RestoredMessagingInstallation {
        val topics = mutableListOf<Pair<String, Boolean>>()
        override suspend fun installationId() = "new-device-fid"
        override suspend fun setTopic(topic: String, enabled: Boolean) {
            delay(1)
            topics += topic to enabled
        }
    }

    private fun client(engine: MockEngine) = HttpClient(engine) {
        install(ContentNegotiation) { json(Json) }
        defaultRequest {
            url("https://test.invalid/")
            contentType(ContentType.Application.Json)
        }
    }
}
