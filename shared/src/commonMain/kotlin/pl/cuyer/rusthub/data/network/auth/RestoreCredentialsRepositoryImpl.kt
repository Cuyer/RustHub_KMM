package pl.cuyer.rusthub.data.network.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.auth.model.mapper.toDomain
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.domain.model.TokenPair
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialChallenge
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository

class RestoreCredentialsRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : RestoreCredentialsRepository, BaseApiResponse(json) {
    override suspend fun beginRegistration(packageName: String) =
        begin("auth/restore/registration/options", packageName)

    override suspend fun beginAuthentication(packageName: String) =
        begin("auth/restore/authentication/options", packageName)

    private suspend fun begin(path: String, packageName: String): RestoreCredentialChallenge {
        val challenge = safeApiCall<ChallengeDto> {
            httpClient.post(path) { setBody(OptionsRequest(packageName)) }
        }.first().getOrThrow()
        require(challenge.challengeId.isNotBlank()) { "Missing restore challenge ID" }
        return RestoreCredentialChallenge(challenge.challengeId, challenge.options.toString())
    }

    override suspend fun finishRegistration(challengeId: String, responseJson: String) {
        safeApiCall<JsonObject> {
            httpClient.post("auth/restore/registration/verify") {
                setBody(VerificationRequest(challengeId, json.decodeFromString(responseJson)))
            }
        }.first().getOrThrow()
    }

    override suspend fun finishAuthentication(
        challengeId: String,
        responseJson: String,
    ): TokenPair = safeApiCall<TokenPairDto> {
        httpClient.post("auth/restore/authentication/verify") {
            setBody(VerificationRequest(challengeId, json.decodeFromString(responseJson)))
        }
    }.first().getOrThrow().toDomain()

    private fun <T> Result<T>.getOrThrow(): T = when (this) {
        is Result.Success -> data
        is Result.Error -> throw exception
    }
}

@Serializable
private data class OptionsRequest(val packageName: String)

@Serializable
private data class ChallengeDto(val challengeId: String, val options: JsonObject)

@Serializable
private data class VerificationRequest(val challengeId: String, val response: JsonObject)
