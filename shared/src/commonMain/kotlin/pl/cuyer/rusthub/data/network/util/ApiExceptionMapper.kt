package pl.cuyer.rusthub.data.network.util

import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import kotlinx.io.IOException
import pl.cuyer.rusthub.data.network.model.ErrorResponse
import pl.cuyer.rusthub.domain.exception.AccountAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.AnonymousUpgradeException
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.FiltersOptionsException
import pl.cuyer.rusthub.domain.exception.ForbiddenException
import pl.cuyer.rusthub.domain.exception.HttpStatusException
import pl.cuyer.rusthub.domain.exception.InternalServerErrorException
import pl.cuyer.rusthub.domain.exception.InvalidCredentialsException
import pl.cuyer.rusthub.domain.exception.InvalidRefreshTokenException
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.exception.RaidLimitException
import pl.cuyer.rusthub.domain.exception.ServersQueryException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.exception.TooManyRequestsException
import pl.cuyer.rusthub.domain.exception.UnauthorizedException
import pl.cuyer.rusthub.domain.exception.UserAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.UsernameTakenException
import pl.cuyer.rusthub.util.rethrowIfCancellation

object ApiExceptionMapper {
    // Wire names the server sends in ErrorResponse.cause. Kept as literals:
    // release builds obfuscate class names, so ::class.simpleName comparisons
    // would never match what the server sends.
    private const val CAUSE_USER_ALREADY_EXISTS = "UserAlreadyExistsException"
    private const val CAUSE_INVALID_CREDENTIALS = "InvalidCredentialsException"
    private const val CAUSE_INVALID_REFRESH_TOKEN = "InvalidRefreshTokenException"
    private const val CAUSE_ANONYMOUS_UPGRADE = "AnonymousUpgradeException"
    private const val CAUSE_SERVERS_QUERY = "ServersQueryException"
    private const val CAUSE_FILTERS_OPTIONS = "FiltersOptionsException"
    private const val CAUSE_FAVORITE_LIMIT = "FavoriteLimitException"
    private const val CAUSE_SUBSCRIPTION_LIMIT = "SubscriptionLimitException"
    private const val CAUSE_RAID_LIMIT = "RaidLimitException"

    private val SERVER_ERRORS = 500..599

    /**
     * `ErrorResponse.reason` under [CAUSE_ANONYMOUS_UPGRADE]: the identity the
     * guest upgraded with already has an account. The backend keeps the cause
     * pinned to the family name so shipped builds still get their copy.
     */
    internal const val REASON_ACCOUNT_ALREADY_EXISTS = "account_already_exists"
    internal const val REASON_USERNAME_TAKEN = "username_taken"
    /** Under [CAUSE_USER_ALREADY_EXISTS]: registration met an account with this e-mail. */
    internal const val REASON_EMAIL_TAKEN = "email_taken"

    /**
     * [statusCode] settles a server failure whose body names no cause: the backend's catch-all
     * 500 carries only an English sentence, which must not reach the user as it is.
     */
    fun fromErrorResponse(errorResponse: ErrorResponse, statusCode: Int? = null): Throwable {
        // Normalize cause so API variations (fully-qualified names or British/American
        // spelling differences like "FavouriteLimitException") are handled.
        val simpleCause = errorResponse.cause?.substringAfterLast('.')
        val normalizedCause = simpleCause?.replace("Favourite", "Favorite")

        return when (normalizedCause) {
            CAUSE_USER_ALREADY_EXISTS -> when (errorResponse.reason) {
                REASON_EMAIL_TAKEN -> AccountAlreadyExistsException(
                    errorResponse.message ?: "An account already uses this e-mail address"
                )
                REASON_USERNAME_TAKEN -> UsernameTakenException(
                    errorResponse.message ?: "This username is already taken"
                )
                else -> UserAlreadyExistsException(
                    errorResponse.message ?: "User already exists"
                )
            }
            CAUSE_INVALID_CREDENTIALS -> InvalidCredentialsException(
                errorResponse.message ?: "Invalid credentials"
            )
            CAUSE_INVALID_REFRESH_TOKEN -> InvalidRefreshTokenException(
                errorResponse.message ?: "Invalid refresh token"
            )
            CAUSE_ANONYMOUS_UPGRADE -> when (errorResponse.reason) {
                REASON_ACCOUNT_ALREADY_EXISTS -> AccountAlreadyExistsException(
                    errorResponse.message ?: "An account already exists for this identity"
                )
                REASON_USERNAME_TAKEN -> UsernameTakenException(
                    errorResponse.message ?: "This username is already taken"
                )
                else -> AnonymousUpgradeException(
                    errorResponse.message ?: "Anonymous upgrade required"
                )
            }
            CAUSE_SERVERS_QUERY -> ServersQueryException(
                errorResponse.message ?: "Servers query error"
            )
            CAUSE_FILTERS_OPTIONS -> FiltersOptionsException(
                errorResponse.message ?: "Filters options error"
            )
            CAUSE_FAVORITE_LIMIT -> FavoriteLimitException(
                errorResponse.message ?: "Favorite limit error"
            )
            CAUSE_SUBSCRIPTION_LIMIT -> SubscriptionLimitException(
                errorResponse.message ?: "Subscription limit error"
            )
            CAUSE_RAID_LIMIT -> RaidLimitException(
                errorResponse.message ?: "Raid limit error"
            )
            else -> fromLimitPayload(errorResponse)
                ?: statusCode?.takeIf { it in SERVER_ERRORS }?.let(::fromStatusCode)
                ?: Exception(errorResponse.message)
        }
    }

    fun fromStatusCode(statusCode: Int): HttpStatusException {
        return when (statusCode) {
            401 -> UnauthorizedException("You are not authorized. Please log in again.")
            403 -> ForbiddenException("You don't have permission to perform this action.")
            404 -> NotFoundException("Resource not found.")
            429 -> TooManyRequestsException("You’re doing that too much. Please wait a moment.")
            503 -> ServiceUnavailableException("Service temporarily unavailable. Try again later.")
            in SERVER_ERRORS -> InternalServerErrorException("HTTP $statusCode error")
            else -> HttpStatusException("HTTP $statusCode error")
        }
    }

    fun fromThrowable(throwable: Throwable): Throwable {
        throwable.rethrowIfCancellation()
        return when (throwable) {
            is ResponseException -> fromStatusCode(throwable.response.status.value)
            is ConnectTimeoutException -> TimeoutException("Connection timed out")
            is SocketTimeoutException -> TimeoutException("Connection timed out")
            is HttpRequestTimeoutException -> TimeoutException("Request timed out")
            // General IO
            is IOException -> NetworkUnavailableException("Network error. Please check your connection.")

            else -> {
                throwable
            }
        }
    }
}

private fun fromLimitPayload(errorResponse: ErrorResponse): Throwable? {
    val text = listOfNotNull(errorResponse.cause, errorResponse.message)
        .joinToString(separator = " ")
        .lowercase()
    val isLimit = text.contains("limit") ||
        text.contains("quota") ||
        text.contains("maximum")
    if (!isLimit) return null

    return when {
        text.contains("favorite") || text.contains("favourite") -> FavoriteLimitException(
            errorResponse.message ?: "Favorite limit error"
        )
        text.contains("subscription") || text.contains("subscribed") -> SubscriptionLimitException(
            errorResponse.message ?: "Subscription limit error"
        )
        text.contains("raid") -> RaidLimitException(
            errorResponse.message ?: "Raid limit error"
        )
        else -> null
    }
}
