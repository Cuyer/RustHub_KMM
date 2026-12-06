package pl.cuyer.rusthub.data.network.console

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ConsoleServerClientImplTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val body = """
        {"page":1,"size":25,"total_pages":3,"total_items":61,"last_fetched_at":"2026-12-06T12:17:30Z",
         "servers":[{"hashId":"a1","name":"Alpha","region":"EUROPE","platform":"CROSSPLAY","official":false,
         "maxPlayers":100,"seed":null,"worldSize":null,"teamLimit":2,"pve":false,"difficulty":null,
         "gatherRate":null,"lootRate":null,"stackRate":null,"wipeSchedule":null,"blueprintWipeSchedule":null,
         "monumentCount":0,"tags":["d11_duo"],"futureField":1}]}
    """.trimIndent()

    @Test
    fun sendsTheQueryAndParsesThePage() = runBlocking {
        val urls = mutableListOf<Url>()
        val client = HttpClient(MockEngine { request ->
            urls += request.url
            respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }) { install(ContentNegotiation) { json(json) } }

        val result = ConsoleServerClientImpl(client, json).getConsoleServers(
            page = 1,
            size = 25,
            query = ConsoleQuery(
                name = "blood forge",
                region = ConsoleRegion.EUROPE,
                platform = ConsolePlatform.PSN,
                official = true,
                teamLimit = 2,
                pve = true,
            ),
        ).first()

        val url = urls.single()
        assertEquals("/console/servers", url.encodedPath)
        val p = url.parameters
        assertEquals("1", p["page"]); assertEquals("25", p["size"])
        assertEquals("blood forge", p["name"]); assertEquals("EUROPE", p["region"])
        assertEquals("PSN", p["platform"]); assertEquals("true", p["official"])
        assertEquals("2", p["teamLimit"]); assertEquals("true", p["pve"])
        val page = assertIs<Result.Success<pl.cuyer.rusthub.domain.model.PagedConsoleServers>>(result).data
        assertEquals(3, page.totalPages)
        assertEquals(listOf("a1"), page.servers.map { it.hashId })
    }

    @Test
    fun leavesUnsetFiltersOff() = runBlocking {
        val urls = mutableListOf<Url>()
        val client = HttpClient(MockEngine { request ->
            urls += request.url
            respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json"))
        }) { install(ContentNegotiation) { json(json) } }
        ConsoleServerClientImpl(client, json).getConsoleServers(0, 25, ConsoleQuery(name = "  ")).first()
        val p = urls.single().parameters
        listOf("name", "region", "platform", "official", "teamLimit", "pve").forEach { assertNull(p[it], it) }
    }
}
