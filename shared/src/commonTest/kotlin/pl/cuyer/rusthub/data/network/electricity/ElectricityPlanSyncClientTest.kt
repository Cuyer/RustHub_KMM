package pl.cuyer.rusthub.data.network.electricity

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushStatus
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncPage
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ElectricityPlanSyncClientTest {
    private val appJson = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private var sent: String? = null
    private var path: String? = null

    private fun client(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) = ElectricityPlanSyncClientImpl(
        HttpClient(
            MockEngine { request ->
                path = request.url.encodedPath
                sent = (request.body as? OutgoingContent.ByteArrayContent)
                    ?.bytes()?.decodeToString()
                handler(request)
            },
        ) {
            install(ContentNegotiation) { json(appJson) }
        },
    )

    private fun MockRequestHandleScope.json(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = respond(
        content = body,
        status = status,
        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
    )

    private fun MockRequestHandleScope.status(code: Int) =
        respond(content = "", status = HttpStatusCode.fromValue(code))

    private val emptyPage =
        """{"results":[],"changes":[],"cursor":0,"hasMore":false,"livePlans":0,"limit":100}"""

    @Test
    fun theRequestCarriesTheCursorAndPlansAsJsonObjects() = runTest {
        client { json(emptyPage) }.sync(
            cursor = 7,
            push = listOf(
                PlanPushEntry("a", baseVersion = null, deleted = false, payload = """{"id":"a"}"""),
                PlanPushEntry("b", baseVersion = 3, deleted = true, payload = null),
            ),
        )

        assertEquals("/electricity/plans/sync", path)
        val body = Json.parseToJsonElement(sent!!).jsonObject
        assertEquals("7", body.getValue("cursor").jsonPrimitive.content)
        val push = body.getValue("push").jsonArray.map { it.jsonObject }
        assertIs<JsonObject>(push[0].getValue("plan"))
        assertEquals("a", push[0].getValue("plan").jsonObject.getValue("id").jsonPrimitive.content)
        assertEquals("3", push[1].getValue("baseVersion").jsonPrimitive.content)
        assertEquals("true", push[1].getValue("deleted").jsonPrimitive.content)
        assertFalse("plan" in push[1])
    }

    @Test
    fun aPageMapsResultsConflictsAndChanges() = runTest {
        val outcome = client {
            json(
                """{"results":[
                    {"id":"a","status":"APPLIED","version":4},
                    {"id":"b","status":"CONFLICT",
                     "current":{"id":"b","version":9,"deleted":false,
                                "plan":{ "id": "b", "x": 1.0 }}},
                    {"id":"c","status":"LIMIT"},
                    {"id":"d","status":"INVALID","reason":"too big"}],
                  "changes":[{"id":"e","version":10,"deleted":true}],
                  "cursor":10,"hasMore":true,"livePlans":3,"limit":100}"""
            )
        }.sync(cursor = 0, push = emptyList())

        assertEquals(
            PlanSyncOutcome.Page(
                PlanSyncPage(
                    results = listOf(
                        PlanPushOutcome("a", PlanPushStatus.APPLIED, 4, null),
                        PlanPushOutcome(
                            "b",
                            PlanPushStatus.CONFLICT,
                            null,
                            RemotePlan("b", 9, false, """{"id":"b","x":1.0}"""),
                        ),
                        PlanPushOutcome("c", PlanPushStatus.LIMIT, null, null),
                        PlanPushOutcome("d", PlanPushStatus.INVALID, null, null, "too big"),
                    ),
                    changes = listOf(RemotePlan("e", 10, true, null)),
                    cursor = 10,
                    hasMore = true,
                    livePlans = 3,
                    limit = 100,
                ),
            ),
            outcome,
        )
    }

    @Test
    fun aConflictWithNoServerPlanHasNoCurrent() = runTest {
        val outcome = client {
            json(
                """{"results":[{"id":"a","status":"CONFLICT","current":null}],"changes":[],
                  "cursor":1,"hasMore":false,"livePlans":0,"limit":100}"""
            )
        }.sync(cursor = 0, push = emptyList())

        val page = assertIs<PlanSyncOutcome.Page>(outcome).page
        assertEquals(
            PlanPushOutcome("a", PlanPushStatus.CONFLICT, null, null),
            page.results.single(),
        )
    }

    @Test
    fun aResultWithAnUnknownStatusIsLeftOut() = runTest {
        val outcome = client {
            json(
                """{"results":[{"id":"a","status":"SOMETHING_NEW"}],"changes":[],
                  "cursor":1,"hasMore":false,"livePlans":0,"limit":100}"""
            )
        }.sync(cursor = 0, push = emptyList())

        assertTrue(assertIs<PlanSyncOutcome.Page>(outcome).page.results.isEmpty())
    }

    @Test
    fun busyThrottledMissingAndFailingServersMeanRetryLater() = runTest {
        for (code in listOf(404, 408, 409, 429, 500, 503)) {
            assertEquals(
                PlanSyncOutcome.RetryLater,
                client { status(code) }.sync(cursor = 0, push = emptyList()),
                "HTTP $code",
            )
        }
    }

    @Test
    fun anUnauthorisedAnswerMeansSignedOut() = runTest {
        assertEquals(
            PlanSyncOutcome.SignedOut,
            client { status(401) }.sync(cursor = 0, push = emptyList()),
        )
    }

    @Test
    fun aRefusedRequestIsRejected() = runTest {
        for (code in listOf(400, 413)) {
            assertEquals(
                PlanSyncOutcome.Rejected,
                client { status(code) }.sync(cursor = 0, push = emptyList()),
                "HTTP $code",
            )
        }
    }

    @Test
    fun aNetworkFailureMeansRetryLater() = runTest {
        assertEquals(
            PlanSyncOutcome.RetryLater,
            client { throw IOException("offline") }.sync(cursor = 0, push = emptyList()),
        )
    }

    @Test
    fun aBodyThatIsNotAPageMeansRetryLater() = runTest {
        assertEquals(
            PlanSyncOutcome.RetryLater,
            client { json("<html>") }.sync(cursor = 0, push = emptyList()),
        )
    }
}
