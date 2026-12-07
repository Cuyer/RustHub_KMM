package pl.cuyer.rusthub.data.network.console

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.ConsoleOrder
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class ConsoleServerClientImplTest {
    private val json = Json { ignoreUnknownKeys = true }

    private val body = """
        {"page":1,"size":25,"total_pages":3,"total_items":61,"last_fetched_at":"2026-12-06T12:17:30Z",
         "servers":[{"hashId":"a1","name":"Alpha","region":"EUROPE","platform":"CROSSPLAY","official":false,
         "maxPlayers":100,"seed":null,"worldSize":null,"teamLimit":2,"pve":false,"difficulty":null,
         "gatherRate":null,"lootRate":null,"stackRate":null,"wipeSchedule":null,"blueprintWipeSchedule":null,
         "monumentCount":0,"tags":["d11_duo"],"futureField":1}]}
    """.trimIndent()

    private val detailBody = """
        {"hashId":"a1","name":"Alpha","region":"EUROPE","platform":"PSN","official":false,
         "maxPlayers":100,"seed":42,"worldSize":4500,"teamLimit":2,"pve":false,"difficulty":null,
         "gatherRate":null,"lootRate":null,"stackRate":null,"wipeSchedule":null,"blueprintWipeSchedule":null,
         "monumentCount":2,"tags":["d11_duo"],"is_favorite":true,
         "last_wipe_at":"2026-12-06T10:00:00Z","next_wipe_at":"2026-12-13T10:00:00Z",
         "last_seen_at":"2026-12-06T12:17:00Z",
         "monuments":[{"slug":"lighthouse","count":2}]}
    """.trimIndent()

    private fun client(
        requests: MutableList<HttpRequestData>,
        responseBody: String = body,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = HttpClient(MockEngine { request ->
        requests += request
        if (status.isSuccess()) {
            respond(responseBody, status, headersOf(HttpHeaders.ContentType, "application/json"))
        } else {
            respondError(status)
        }
    }) { install(ContentNegotiation) { json(json) } }

    @Test
    fun sendsTheQueryAndParsesThePage() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        val result = ConsoleServerClientImpl(client(requests), json).getConsoleServers(
            page = 1,
            size = 25,
            query = ConsoleQuery(
                name = "blood forge",
                region = ConsoleRegion.EUROPE,
                platform = ConsolePlatform.PSN,
                official = true,
                teamLimit = 2,
                pve = true,
                tab = ConsoleListTab.FAVOURITES,
            ),
        ).first()

        val url = requests.single().url
        assertEquals("/console/servers", url.encodedPath)
        val p = url.parameters
        assertEquals("1", p["page"]); assertEquals("25", p["size"])
        assertEquals("blood forge", p["name"]); assertEquals("EUROPE", p["region"])
        assertEquals("PSN", p["platform"]); assertEquals("true", p["official"])
        assertEquals("2", p["teamLimit"]); assertEquals("true", p["pve"])
        assertEquals("true", p["favourites"])
        assertNull(p["order"])
        val page = assertIs<Result.Success<pl.cuyer.rusthub.domain.model.PagedConsoleServers>>(result).data
        assertEquals(3, page.totalPages)
        assertEquals(listOf("a1"), page.servers.map { it.hashId })
    }

    @Test
    fun leavesUnsetFiltersOff() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        ConsoleServerClientImpl(client(requests), json)
            .getConsoleServers(0, 25, ConsoleQuery(name = "  ")).first()

        val p = requests.single().url.parameters
        listOf("name", "region", "platform", "official", "teamLimit", "pve", "favourites", "order")
            .forEach { assertNull(p[it], it) }
    }

    @Test
    fun wipingSoonTabAsksForTheNextWipeOrderAndNoFavourites() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        ConsoleServerClientImpl(client(requests), json)
            .getConsoleServers(0, 25, ConsoleQuery(tab = ConsoleListTab.WIPING_SOON)).first()

        val p = requests.single().url.parameters
        assertEquals("NEXT_WIPE", p["order"])
        assertNull(p["favourites"])
    }

    @Test
    fun recommendedOrderIsSentOnAllAndFavouritesOnly() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()
        val repository = ConsoleServerClientImpl(client(requests), json)

        repository.getConsoleServers(0, 25, ConsoleQuery(order = ConsoleOrder.RECOMMENDED)).first()
        repository.getConsoleServers(
            0,
            25,
            ConsoleQuery(tab = ConsoleListTab.FAVOURITES, order = ConsoleOrder.RECOMMENDED),
        ).first()
        repository.getConsoleServers(
            0,
            25,
            ConsoleQuery(tab = ConsoleListTab.WIPING_SOON, order = ConsoleOrder.RECOMMENDED),
        ).first()

        assertEquals("RECOMMENDED", requests[0].url.parameters["order"])
        assertEquals("RECOMMENDED", requests[1].url.parameters["order"])
        assertEquals("true", requests[1].url.parameters["favourites"])
        assertEquals("NEXT_WIPE", requests[2].url.parameters["order"])
    }

    @Test
    fun joinIntentPostsToTheServerEndpoint() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        val result = ConsoleServerClientImpl(client(requests, ""), json)
            .recordConsoleJoinIntent("a1").first()

        assertIs<Result.Success<Unit>>(result)
        assertEquals(HttpMethod.Post, requests.single().method)
        assertEquals("/console/servers/a1/join-intent", requests.single().url.encodedPath)
    }

    @Test
    fun tabsAskTheBackendWhetherWipingSoonHasData() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        val on = ConsoleServerClientImpl(
            client(requests, """{"wiping_soon":true,"recommended":true}"""),
            json,
        ).getConsoleTabs().first()
        val off = ConsoleServerClientImpl(client(requests, "{}"), json).getConsoleTabs().first()

        assertEquals("/console/tabs", requests.first().url.encodedPath)
        assertEquals(
            ConsoleTabs(wipingSoon = true, recommended = true),
            assertIs<Result.Success<ConsoleTabs>>(on).data,
        )
        assertEquals(ConsoleTabs(wipingSoon = false), assertIs<Result.Success<ConsoleTabs>>(off).data)
    }

    @Test
    fun oldPayloadWithoutParityFieldsDecodesWithSafeDefaults() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()

        val result = ConsoleServerClientImpl(client(requests), json)
            .getConsoleServers(0, 25, ConsoleQuery()).first()

        val server = assertIs<Result.Success<pl.cuyer.rusthub.domain.model.PagedConsoleServers>>(result)
            .data.servers.single()
        assertFalse(server.isFavorite)
        assertNull(server.lastWipeAt)
        assertNull(server.nextWipeAt)
        assertNull(server.lastSeenAt)
        assertTrue(server.monuments.isEmpty())
    }

    @Test
    fun detailRequestsHashIdAndMapsOneItem() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()
        val client = client(requests, detailBody)

        val result = ConsoleServerClientImpl(client, json).getConsoleServer("a1").first()

        assertEquals(HttpMethod.Get, requests.single().method)
        assertEquals("/console/servers/a1", requests.single().url.encodedPath)
        val server = assertIs<Result.Success<pl.cuyer.rusthub.domain.model.ConsoleServer>>(result).data
        assertTrue(server.isFavorite)
        assertEquals(Instant.parse("2026-12-06T10:00:00Z"), server.lastWipeAt)
        assertEquals(Instant.parse("2026-12-13T10:00:00Z"), server.nextWipeAt)
        assertEquals(Instant.parse("2026-12-06T12:17:00Z"), server.lastSeenAt)
        assertEquals(listOf(ConsoleMonument("lighthouse", 2)), server.monuments)
    }

    @Test
    fun detail404BecomesNotFound() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()
        val client = client(requests, status = HttpStatusCode.NotFound)

        val result = ConsoleServerClientImpl(client, json).getConsoleServer("gone").first()

        assertTrue(assertIs<Result.Error>(result).exception is NotFoundException)
    }

    @Test
    fun followPostsAndUnfollowDeletes() = runBlocking {
        val requests = mutableListOf<HttpRequestData>()
        val client = HttpClient(MockEngine { request ->
            requests += request
            respond("", if (request.method == HttpMethod.Post) HttpStatusCode.Created else HttpStatusCode.NoContent)
        }) { install(ContentNegotiation) { json(json) } }
        val repository = ConsoleServerClientImpl(client, json)

        assertIs<Result.Success<Unit>>(repository.addConsoleFavourite("a1").first())
        assertIs<Result.Success<Unit>>(repository.removeConsoleFavourite("a1").first())

        assertEquals(listOf(HttpMethod.Post, HttpMethod.Delete), requests.map { it.method })
        assertEquals(
            listOf("/console/favourites/a1", "/console/favourites/a1"),
            requests.map { it.url.encodedPath },
        )
    }

    @Test
    fun favouriteLimit409MapsToDomainException() = runBlocking {
        val errorBody = """{"message":"Favourite limit reached","cause":"FavouriteLimitException"}"""
        val client = HttpClient(MockEngine {
            respond(errorBody, HttpStatusCode.Conflict, headersOf(HttpHeaders.ContentType, "application/json"))
        }) { install(ContentNegotiation) { json(json) } }

        val result = ConsoleServerClientImpl(client, json).addConsoleFavourite("a1").first()

        assertTrue(assertIs<Result.Error>(result).exception is FavoriteLimitException)
    }
}
