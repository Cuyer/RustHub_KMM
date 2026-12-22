package pl.cuyer.rusthub.data.network.util

import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import pl.cuyer.rusthub.data.network.model.ErrorResponse
import pl.cuyer.rusthub.domain.exception.AccountAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.AnonymousUpgradeException
import pl.cuyer.rusthub.domain.exception.InternalServerErrorException
import pl.cuyer.rusthub.domain.exception.ServersQueryException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.exception.UsernameTakenException
import pl.cuyer.rusthub.domain.exception.UserAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.RaidLimitException
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class ApiExceptionMapperTest {
    @Test
    fun fromThrowableRethrowsCancellation() {
        assertFailsWith<CancellationException> {
            ApiExceptionMapper.fromThrowable(CancellationException("cancelled"))
        }
    }

    @Test
    fun fromThrowableRethrowsCoroutineTimeoutCancellation() {
        val timeout = assertFailsWith<TimeoutCancellationException> {
            runBlocking {
                withTimeout(1) {
                    delay(100)
                }
            }
        }

        assertFailsWith<TimeoutCancellationException> {
            ApiExceptionMapper.fromThrowable(timeout)
        }
    }

    @Test
    fun fromThrowableMapsKtorRequestTimeout() {
        val mapped = ApiExceptionMapper.fromThrowable(
            HttpRequestTimeoutException("https://example.com", 1_000L)
        )

        assertIs<TimeoutException>(mapped)
    }

    @Test
    fun fromErrorResponseMapsBritishFavouriteLimitCause() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(
                cause = "pl.cuyer.rusthub.domain.exception.FavouriteLimitException",
                message = "Favourite limit reached",
            )
        )

        assertIs<FavoriteLimitException>(mapped)
    }

    @Test
    fun fromErrorResponseMapsSubscriptionLimitMessageFallback() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(
                message = "Subscription quota reached",
            )
        )

        assertIs<SubscriptionLimitException>(mapped)
    }

    @Test
    fun fromErrorResponseMapsRaidLimitCause() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(
                cause = "pl.cuyer.rusthub.domain.exception.RaidLimitException",
                message = "Raid limit reached",
            )
        )

        assertIs<RaidLimitException>(mapped)
    }

    @Test
    fun fromErrorResponseMapsRaidLimitMessageFallback() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(
                message = "Raid quota reached",
            )
        )

        assertIs<RaidLimitException>(mapped)
    }

    @Test
    fun anonymousUpgradeIntoAnExistingAccountMapsToItsOwnException() {
        // The backend keeps the cause pinned to the family name for shipped
        // builds and narrows it with `reason`; this build reads the reason.
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(
                message = "exists",
                cause = "AnonymousUpgradeException",
                reason = "account_already_exists",
            )
        )

        assertIs<AccountAlreadyExistsException>(mapped)
    }

    @Test
    fun anonymousUpgradeWithoutAReasonStaysGeneric() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(message = "nope", cause = "AnonymousUpgradeException")
        )

        assertIs<AnonymousUpgradeException>(mapped)
    }

    @Test
    fun anonymousUpgradeWithATakenUsernameMapsToItsOwnException() {
        val mapped = ApiExceptionMapper.fromErrorResponse(
            ErrorResponse(message = "taken", cause = "AnonymousUpgradeException", reason = "username_taken")
        )

        assertIs<UsernameTakenException>(mapped)
    }

    @Test
    fun registrationCollisionsNarrowByReasonAndStayGenericWithout() {
        assertIs<AccountAlreadyExistsException>(
            ApiExceptionMapper.fromErrorResponse(
                ErrorResponse(message = "e", cause = "UserAlreadyExistsException", reason = "email_taken")
            )
        )
        assertIs<UsernameTakenException>(
            ApiExceptionMapper.fromErrorResponse(
                ErrorResponse(message = "u", cause = "UserAlreadyExistsException", reason = "username_taken")
            )
        )
        assertIs<UserAlreadyExistsException>(
            ApiExceptionMapper.fromErrorResponse(
                ErrorResponse(message = "old", cause = "UserAlreadyExistsException")
            )
        )
    }

    @Test
    fun aServerFailureWithoutACauseIsNotShownInTheServersOwnWords() {
        val catchAll = ErrorResponse(message = "Internal server error")

        assertIs<InternalServerErrorException>(ApiExceptionMapper.fromErrorResponse(catchAll, 500))
        assertIs<ServiceUnavailableException>(ApiExceptionMapper.fromErrorResponse(catchAll, 503))
        assertIs<InternalServerErrorException>(ApiExceptionMapper.fromStatusCode(502))
        // A cause of ours still wins over the status.
        assertIs<ServersQueryException>(
            ApiExceptionMapper.fromErrorResponse(ErrorResponse("q", "ServersQueryException"), 500)
        )
    }
}
