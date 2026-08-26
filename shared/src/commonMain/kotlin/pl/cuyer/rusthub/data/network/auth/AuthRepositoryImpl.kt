package pl.cuyer.rusthub.data.network.auth

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.auth.model.AccessTokenDto
import pl.cuyer.rusthub.data.network.auth.model.AppleLoginRequest
import pl.cuyer.rusthub.data.network.auth.model.ChangePasswordRequest
import pl.cuyer.rusthub.data.network.auth.model.DeleteAccountRequest
import pl.cuyer.rusthub.data.network.auth.model.ForgotPasswordRequest
import pl.cuyer.rusthub.data.network.auth.model.GoogleLoginRequest
import pl.cuyer.rusthub.data.network.auth.model.LoginRequest
import pl.cuyer.rusthub.data.network.auth.model.RefreshRequest
import pl.cuyer.rusthub.data.network.auth.model.RegisterRequest
import pl.cuyer.rusthub.data.network.auth.model.TokenPairDto
import pl.cuyer.rusthub.data.network.auth.model.UpgradeRequest
import pl.cuyer.rusthub.data.network.auth.model.UserExistsResponseDto
import pl.cuyer.rusthub.data.network.auth.model.VkLoginRequest
import pl.cuyer.rusthub.data.network.auth.model.mapper.toDomain
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.domain.model.AccessToken
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.TokenPair
import pl.cuyer.rusthub.domain.model.UserExistsInfo
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.AuthLogoutLogger

class AuthRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json
) : AuthRepository, BaseApiResponse(json) {
    override fun register(
        email: String,
        password: String,
        username: String
    ): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/register") {
                setBody(RegisterRequest(username, password, email))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun login(
        username: String,
        password: String
    ): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/login") {
                setBody(LoginRequest(username, password))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun refresh(refreshToken: String): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/refresh") {
                setBody(RefreshRequest(refreshToken))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun upgrade(
        username: String,
        email: String,
        password: String
    ): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/upgrade") {
                setBody(
                    UpgradeRequest(
                        username = username,
                        password = password,
                        email = email,
                    )
                )
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun authAnonymously(): Flow<Result<AccessToken>> {
        return safeApiCall<AccessTokenDto> {
            httpClient.post("auth/anonymous")
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun loginWithGoogle(token: String): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/google") {
                setBody(GoogleLoginRequest(token))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun loginWithApple(token: String, displayName: String?): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/apple") {
                setBody(AppleLoginRequest(token = token, displayName = displayName))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun upgradeWithApple(token: String, displayName: String?): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/upgrade") {
                setBody(
                    UpgradeRequest(
                        token = token,
                        provider = AuthProvider.APPLE,
                        displayName = displayName,
                    ),
                )
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun upgradeWithGoogle(token: String): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/upgrade") {
                setBody(UpgradeRequest(token = token))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun loginWithVk(
        code: String,
        deviceId: String,
        codeVerifier: String,
    ): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/vk") {
                setBody(VkLoginRequest(code, deviceId, codeVerifier))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun upgradeWithVk(
        code: String,
        deviceId: String,
        codeVerifier: String,
    ): Flow<Result<TokenPair>> {
        return safeApiCall<TokenPairDto> {
            httpClient.post("auth/upgrade") {
                setBody(
                    UpgradeRequest(
                        provider = AuthProvider.VK,
                        code = code,
                        deviceId = deviceId,
                        codeVerifier = codeVerifier,
                    )
                )
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun logout(): Flow<Result<Unit>> {
        return safeApiCall<Unit> {
            AuthLogoutLogger.debug("network.logout.request_start")
            httpClient.post("auth/logout").also { response ->
                AuthLogoutLogger.debug(
                    event = "network.logout.response_received",
                    details = "status=${response.status.value}"
                )
            }
        }.map { result ->
            when (result) {
                is Result.Success -> {
                    AuthLogoutLogger.debug("network.logout.result_success")
                    Result.Success(Unit)
                }
                is Result.Error -> {
                    AuthLogoutLogger.warn(
                        event = "network.logout.result_error",
                        details = AuthLogoutLogger.throwableSummary(result.exception),
                        throwable = result.exception
                    )
                    result
                }
            }
        }
    }

    override fun deleteAccount(password: String): Flow<Result<Unit>> {
        return safeApiCall<Unit> {
            httpClient.post("auth/delete") {
                setBody(DeleteAccountRequest(password))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(Unit)
                is Result.Error -> result
            }
        }
    }

    override fun changePassword(oldPassword: String, newPassword: String): Flow<Result<Unit>> {
        return safeApiCall<Unit> {
            httpClient.post("auth/password") {
                setBody(ChangePasswordRequest(oldPassword, newPassword))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(Unit)
                is Result.Error -> result
            }
        }
    }

    override fun checkUserExists(email: String): Flow<Result<UserExistsInfo>> {
        return safeApiCall<UserExistsResponseDto> {
            httpClient.get("auth/email-exists") {
                parameter("email", email)
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    override fun requestPasswordReset(email: String): Flow<Result<Unit>> {
        return safeApiCall<Unit> {
            httpClient.post("auth/forgot-password") {
                setBody(ForgotPasswordRequest(email))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(Unit)
                is Result.Error -> result
            }
        }
    }
}
