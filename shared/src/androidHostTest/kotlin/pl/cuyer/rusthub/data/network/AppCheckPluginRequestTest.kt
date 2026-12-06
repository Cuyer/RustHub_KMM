package pl.cuyer.rusthub.data.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test
import pl.cuyer.rusthub.domain.model.AppCheckTokenResult
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppCheckPluginRequestTest {
    private val sentHeaders = mutableListOf<String?>()

    private fun client(provider: AppCheckTokenProvider, status: HttpStatusCode = HttpStatusCode.OK) =
        HttpClient(MockEngine { request ->
            sentHeaders += request.headers[APP_CHECK_HEADER]
            respond("{}", status)
        }) {
            install(AppCheckPlugin) { this.provider = provider }
        }

    @Test
    fun nonAttestedRequestIsSentWithNoAppCheckHeaderAndNoProviderCall() = runBlocking<Unit> {
        val provider = mockk<AppCheckTokenProvider>()
        val http = client(provider)

        http.get("https://api.test/servers")
        http.post("https://api.test/auth/refresh")

        assertEquals(listOf<String?>(null, null), sentHeaders)
        coVerify(exactly = 0) { provider.currentToken(any(), any()) }
    }

    // Play Integrity can take a minute to mint (Google's guidance); sign-in waits for it
    // rather than failing after 8 s, and the screen says it is verifying the device.
    @Test
    fun attestedRequestWaitsUpToTheSixtySecondBudget() = runBlocking<Unit> {
        val provider = mockk<AppCheckTokenProvider>()
        coEvery { provider.currentToken(any(), any()) } returns AppCheckTokenResult.Success("tok")

        client(provider).post("https://api.test/auth/anonymous")

        assertEquals(listOf<String?>("tok"), sentHeaders)
        coVerify(exactly = 1) { provider.currentToken(60_000L, false) }
    }

    // A 403 on a route that carried no token is the server's own verdict (origin guard,
    // permissions), never an App Check rejection, so it is neither resent nor re-labelled.
    @Test
    fun a403OnANonAttestedRouteIsNotTreatedAsAnAppCheckRejection() = runBlocking<Unit> {
        val provider = mockk<AppCheckTokenProvider>()
        val response: HttpResponse = client(provider, HttpStatusCode.Forbidden).get("https://api.test/me")

        assertEquals(HttpStatusCode.Forbidden, response.status)
        assertEquals(1, sentHeaders.size)
        assertNull(sentHeaders.single())
        coVerify(exactly = 0) { provider.currentToken(any(), any()) }
    }
}
