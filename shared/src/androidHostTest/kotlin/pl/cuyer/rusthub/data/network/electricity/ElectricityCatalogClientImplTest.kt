package pl.cuyer.rusthub.data.network.electricity

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.WATER_PUMP
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.json
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.waterPump
import pl.cuyer.rusthub.domain.model.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ElectricityCatalogClientImplTest {

    /** The production client installs the same plugin (RustHubHttpClient). */
    private fun client(engine: MockEngine) = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
    }

    @Test
    fun asksForItemsIoInTheGivenLanguage() = runBlocking {
        val seen = mutableListOf<HttpRequestData>()
        val engine = MockEngine { request ->
            seen += request
            respond(
                content = """{"items":[$WATER_PUMP]}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val api = ElectricityCatalogClientImpl(client(engine), json)

        val result = api.getCatalog(Language.GERMAN).first()

        val url = seen.single().url
        assertTrue(url.encodedPath.endsWith("/items/io"), url.toString())
        assertEquals("de", url.parameters["language"])
        assertEquals(Result.Success(listOf(waterPump)), result)
    }

    @Test
    fun aServerErrorIsAnError() = runBlocking<Unit> {
        val engine = MockEngine { respondError(HttpStatusCode.ServiceUnavailable) }
        val api = ElectricityCatalogClientImpl(client(engine), json)

        assertIs<Result.Error>(api.getCatalog(Language.ENGLISH).first())
    }
}
