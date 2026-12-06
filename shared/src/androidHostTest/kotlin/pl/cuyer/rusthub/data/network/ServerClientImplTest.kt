package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.data.network.server.ServerClientImpl
import pl.cuyer.rusthub.domain.model.ServerQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ServerClientImplTest {
    @Test
    fun sendsVerifiedOnlyWhenTheFilterIsOn() = runBlocking {
        val seen = mutableListOf<Parameters>()
        val client = HttpClient(MockEngine { request ->
            seen += request.url.parameters
            respondError(HttpStatusCode.BadRequest)
        })
        val api = ServerClientImpl(client, Json { ignoreUnknownKeys = true })

        api.getServers(page = 0, size = 20, query = ServerQuery(verified = true), searchQuery = null).first()
        api.getServers(page = 0, size = 20, query = ServerQuery(), searchQuery = null).first()

        assertEquals("true", seen[0]["verified"])
        assertNull(seen[1]["verified"])
    }
}
