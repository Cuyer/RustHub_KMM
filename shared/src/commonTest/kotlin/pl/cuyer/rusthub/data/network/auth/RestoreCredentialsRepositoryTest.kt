package pl.cuyer.rusthub.data.network.auth

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RestoreCredentialsRepositoryTest {
    private val codec = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    @Test
    fun creationOptionsArePassedToTheProviderWithoutAnExtraWrapper() = runBlocking<Unit> {
        withRepository(OPTIONS) { repository, requests ->
            val challenge = repository.beginRegistration("pl.cuyer.rusthub.android")
            assertEquals("nonce", challenge.challengeId)
            assertEquals("YWNjb3VudA", codec.parseToJsonElement(challenge.requestJson)
                .jsonObject["user"]!!.jsonObject["id"]!!.jsonPrimitive.content)
            val request = requests.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/auth/restore/registration/options", request.url.encodedPath)
            assertEquals("pl.cuyer.rusthub.android", body(request)["packageName"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun usernameLessRetrievalOptionsUseThePublicEndpoint() = runBlocking<Unit> {
        withRepository("""{"challengeId":"nonce","options":{"challenge":"abc","rpId":"rusthub.me"}}""") { repository, requests ->
            val challenge = repository.beginAuthentication("pl.cuyer.rusthub.android")
            assertEquals("rusthub.me", codec.parseToJsonElement(challenge.requestJson)
                .jsonObject["rpId"]!!.jsonPrimitive.content)
            assertEquals("/auth/restore/authentication/options", requests.single().url.encodedPath)
            assertFalse(body(requests.single()).containsKey("username"))
        }
    }

    @Test
    fun providerRegistrationJsonIsUploadedAsAnObject() = runBlocking<Unit> {
        withRepository("""{"registered":true}""") { repository, requests ->
            repository.finishRegistration("nonce", """{"id":"key","response":{"attestationObject":"proof"}}""")
            assertEquals("/auth/restore/registration/verify", requests.single().url.encodedPath)
            val payload = body(requests.single())
            assertEquals("nonce", payload["challengeId"]!!.jsonPrimitive.content)
            assertEquals("proof", payload["response"]!!.jsonObject["response"]!!.jsonObject
                ["attestationObject"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun assertionResponseMapsTheCompleteAnonymousSession() = runBlocking<Unit> {
        withRepository("""{"accessToken":"access","refreshToken":"refresh","username":"guest","email":null,"provider":"ANONYMOUS","subscribed":true,"emailConfirmed":false,"obfuscatedId":"account","accountDurability":"PERMANENT","anonymousExpiresAt":null}""") { repository, requests ->
            val tokens = repository.finishAuthentication("nonce", """{"id":"key","response":{"signature":"proof"}}""")
            assertEquals("/auth/restore/authentication/verify", requests.single().url.encodedPath)
            assertEquals("proof", body(requests.single())["response"]!!.jsonObject["response"]!!.jsonObject
                ["signature"]!!.jsonPrimitive.content)
            assertEquals("access", tokens.accessToken)
            assertEquals("refresh", tokens.refreshToken)
            assertEquals("account", tokens.obfuscatedId)
            assertEquals(AuthProvider.ANONYMOUS, tokens.provider)
            assertEquals(AccountDurability.Permanent, tokens.accountDurability)
            assertTrue(tokens.subscribed)
            assertNull(tokens.email)
            assertNull(tokens.anonymousExpiresAt)
        }
    }

    @Test
    fun rejectedAssertionsNeverReturnATokenPairOrRetry() = runBlocking<Unit> {
        withRepository("{}", HttpStatusCode.Unauthorized) { repository, requests ->
            assertFails { repository.finishAuthentication("nonce", """{"id":"key"}""") }
            assertEquals(1, requests.size)
        }
    }

    private suspend fun body(request: HttpRequestData) =
        codec.parseToJsonElement(request.body.toByteArray().decodeToString()).jsonObject

    private suspend fun withRepository(
        response: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        test: suspend (RestoreCredentialsRepositoryImpl, List<HttpRequestData>) -> Unit,
    ) {
        val requests = mutableListOf<HttpRequestData>()
        val client = HttpClient(MockEngine { request ->
            requests += request
            respond(response, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }) {
            install(ContentNegotiation) { json(codec) }
            defaultRequest { url("https://restore.test/"); contentType(ContentType.Application.Json) }
        }
        try { test(RestoreCredentialsRepositoryImpl(client, codec), requests) }
        finally { client.close() }
    }

    private companion object {
        const val OPTIONS = """{"challengeId":"nonce","options":{"challenge":"abc","user":{"id":"YWNjb3VudA"},"rp":{"id":"rusthub.me"}}}"""
    }
}
