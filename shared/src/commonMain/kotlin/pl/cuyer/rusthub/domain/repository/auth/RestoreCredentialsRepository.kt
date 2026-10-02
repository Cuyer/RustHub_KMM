package pl.cuyer.rusthub.domain.repository.auth

import pl.cuyer.rusthub.domain.model.TokenPair

data class RestoreCredentialChallenge(val challengeId: String, val requestJson: String)

interface RestoreCredentialsRepository {
    suspend fun beginRegistration(packageName: String): RestoreCredentialChallenge
    suspend fun finishRegistration(challengeId: String, responseJson: String)
    suspend fun beginAuthentication(packageName: String): RestoreCredentialChallenge
    suspend fun finishAuthentication(challengeId: String, responseJson: String): TokenPair
}
