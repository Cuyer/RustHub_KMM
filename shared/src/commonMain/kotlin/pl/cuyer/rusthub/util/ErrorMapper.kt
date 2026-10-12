package pl.cuyer.rusthub.util

import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.account_already_exists_sign_in
import pl.cuyer.rusthub.auth_error
import pl.cuyer.rusthub.error_app_check_api_unavailable
import pl.cuyer.rusthub.error_app_check_configuration
import pl.cuyer.rusthub.error_app_check_install_unverified
import pl.cuyer.rusthub.error_app_check_preparing
import pl.cuyer.rusthub.error_app_check_rate_limited
import pl.cuyer.rusthub.error_app_check_rejected
import pl.cuyer.rusthub.error_app_check_timeout
import pl.cuyer.rusthub.error_app_check_unknown
import pl.cuyer.rusthub.error_app_check_unreachable
import pl.cuyer.rusthub.error_bad_request
import pl.cuyer.rusthub.error_fetching_filters
import pl.cuyer.rusthub.error_fetching_servers
import pl.cuyer.rusthub.error_forbidden
import pl.cuyer.rusthub.error_invalid_refresh_token
import pl.cuyer.rusthub.error_network
import pl.cuyer.rusthub.error_not_found
import pl.cuyer.rusthub.error_server
import pl.cuyer.rusthub.error_service_unavailable
import pl.cuyer.rusthub.error_timeout
import pl.cuyer.rusthub.error_unauthorized
import pl.cuyer.rusthub.error_unknown
import pl.cuyer.rusthub.play_services_required
import pl.cuyer.rusthub.play_store_required
import pl.cuyer.rusthub.play_store_sign_in_required
import pl.cuyer.rusthub.provide_credentials_or_connect_google_account_to_upgrade
import pl.cuyer.rusthub.provided_credentials_incorrect
import pl.cuyer.rusthub.user_already_exists
import pl.cuyer.rusthub.username_taken
import pl.cuyer.rusthub.wait_before_resending
import pl.cuyer.rusthub.domain.exception.AccountAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.AnonymousUpgradeException
import pl.cuyer.rusthub.domain.exception.AppCheckUnavailableException
import pl.cuyer.rusthub.domain.exception.AuthException
import pl.cuyer.rusthub.domain.exception.BadRequestException
import pl.cuyer.rusthub.domain.exception.ConnectivityException
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.FiltersException
import pl.cuyer.rusthub.domain.exception.FiltersOptionsException
import pl.cuyer.rusthub.domain.exception.ForbiddenException
import pl.cuyer.rusthub.domain.exception.HttpStatusException
import pl.cuyer.rusthub.domain.exception.InternalServerErrorException
import pl.cuyer.rusthub.domain.exception.InvalidCredentialsException
import pl.cuyer.rusthub.domain.exception.InvalidRefreshTokenException
import pl.cuyer.rusthub.domain.exception.NetworkUnavailableException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.exception.RaidLimitException
import pl.cuyer.rusthub.domain.exception.RaidsException
import pl.cuyer.rusthub.domain.exception.ServersException
import pl.cuyer.rusthub.domain.exception.ServersQueryException
import pl.cuyer.rusthub.domain.exception.ServiceUnavailableException
import pl.cuyer.rusthub.domain.exception.SessionPersistenceException
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.exception.TimeoutException
import pl.cuyer.rusthub.domain.exception.TooManyRequestsException
import pl.cuyer.rusthub.domain.exception.UnauthorizedException
import pl.cuyer.rusthub.domain.exception.UserAlreadyExistsException
import pl.cuyer.rusthub.domain.exception.UsernameTakenException
import pl.cuyer.rusthub.domain.model.AppCheckFailureReason

fun Throwable.toUserMessage(stringProvider: StringProvider): String? {
    return when (this) {
        // Checked before the ConnectivityException family it belongs to: an
        // App Check failure is not a connection problem, and telling the user
        // to "check your connection" when the connection is fine leaves them
        // with nothing to do — which is exactly how this got reported.
        is AppCheckUnavailableException -> stringProvider.get(reason.toStringResource())
        is InvalidCredentialsException -> stringProvider.get(SharedRes.strings.provided_credentials_incorrect)
        is UserAlreadyExistsException -> stringProvider.get(SharedRes.strings.user_already_exists)
        is InvalidRefreshTokenException -> stringProvider.get(SharedRes.strings.error_invalid_refresh_token)
        is SessionPersistenceException -> stringProvider.get(SharedRes.strings.auth_error)
        is AnonymousUpgradeException -> stringProvider.get(SharedRes.strings.provide_credentials_or_connect_google_account_to_upgrade)
        is AccountAlreadyExistsException -> stringProvider.get(SharedRes.strings.account_already_exists_sign_in)
        is UsernameTakenException -> stringProvider.get(SharedRes.strings.username_taken)
        is NetworkUnavailableException -> stringProvider.get(SharedRes.strings.error_network)
        is TimeoutException -> stringProvider.get(SharedRes.strings.error_timeout)
        is ServiceUnavailableException -> stringProvider.get(SharedRes.strings.error_service_unavailable)
        is BadRequestException -> stringProvider.get(SharedRes.strings.error_bad_request)
        is InternalServerErrorException -> stringProvider.get(SharedRes.strings.error_server)
        is UnauthorizedException -> stringProvider.get(SharedRes.strings.error_unauthorized)
        is ForbiddenException -> stringProvider.get(SharedRes.strings.error_forbidden)
        is NotFoundException -> stringProvider.get(SharedRes.strings.error_not_found)
        is TooManyRequestsException -> stringProvider.get(SharedRes.strings.wait_before_resending)
        is FiltersOptionsException -> stringProvider.get(SharedRes.strings.error_fetching_filters)
        is ServersQueryException -> stringProvider.get(SharedRes.strings.error_fetching_servers)
        is FavoriteLimitException, is SubscriptionLimitException, is RaidLimitException -> null
        is HttpStatusException -> stringProvider.get(SharedRes.strings.error_unknown)
        else -> this.message ?: stringProvider.get(SharedRes.strings.error_unknown)
    }
}

/**
 * Copy for each App Check failure. Every entry names the thing that is actually
 * wrong and, where the user can do something, what that is — a device with no
 * Play Store cannot be fixed by checking Wi-Fi.
 */
private fun AppCheckFailureReason.toStringResource(): StringResource {
    return when (this) {
        AppCheckFailureReason.PLAY_STORE_MISSING ->
            SharedRes.strings.play_store_required
        AppCheckFailureReason.PLAY_STORE_ACCOUNT_MISSING ->
            SharedRes.strings.play_store_sign_in_required
        AppCheckFailureReason.PLAY_SERVICES_MISSING ->
            SharedRes.strings.play_services_required
        AppCheckFailureReason.INTEGRITY_API_UNAVAILABLE ->
            SharedRes.strings.error_app_check_api_unavailable
        AppCheckFailureReason.APP_INSTALL_UNVERIFIED ->
            SharedRes.strings.error_app_check_install_unverified
        AppCheckFailureReason.ATTESTATION_UNREACHABLE ->
            SharedRes.strings.error_app_check_unreachable
        AppCheckFailureReason.RATE_LIMITED ->
            SharedRes.strings.error_app_check_rate_limited
        AppCheckFailureReason.CONFIGURATION ->
            SharedRes.strings.error_app_check_configuration
        AppCheckFailureReason.TIMEOUT ->
            SharedRes.strings.error_app_check_timeout
        // Deliberately not the timeout copy. The verification did not fail and
        // did not take "too long" in any sense the user can act on — it is
        // still running, and it will normally have finished by the time they
        // tap again, so "try again" is genuinely the right instruction here in
        // a way it is not for the other reasons.
        AppCheckFailureReason.PREPARING ->
            SharedRes.strings.error_app_check_preparing
        // The backend's verdict on a token it was handed, not a device problem:
        // "try again in a moment" is right because the next mint is very likely
        // to be accepted, and "no permission" would have been simply untrue.
        AppCheckFailureReason.REJECTED ->
            SharedRes.strings.error_app_check_rejected
        AppCheckFailureReason.UNKNOWN ->
            SharedRes.strings.error_app_check_unknown
    }
}

/**
 * Stable, low-cardinality `reason` value for analytics failure events.
 *
 * Literal names, not `::class.simpleName`: release builds obfuscate class
 * names, and Firebase Analytics params are not deobfuscated by the uploaded
 * mapping file (that only applies to Crashlytics).
 */
fun Throwable.toAnalyticsReason(): String {
    return when (this) {
        // Carries the reason so the failure distribution is visible without a
        // Crashlytics dive — which device/region problem is costing logins is
        // the whole question here. Eleven values, so cardinality stays low.
        is AppCheckUnavailableException -> "AppCheckUnavailableException_${reason.code}"
        is InvalidCredentialsException -> "InvalidCredentialsException"
        is UserAlreadyExistsException -> "UserAlreadyExistsException"
        is InvalidRefreshTokenException -> "InvalidRefreshTokenException"
        is SessionPersistenceException -> "SessionPersistenceException"
        is AnonymousUpgradeException -> "AnonymousUpgradeException"
        is AccountAlreadyExistsException -> "AccountAlreadyExistsException"
        is UsernameTakenException -> "UsernameTakenException"
        is NetworkUnavailableException -> "NetworkUnavailableException"
        is TimeoutException -> "TimeoutException"
        is ServiceUnavailableException -> "ServiceUnavailableException"
        is BadRequestException -> "BadRequestException"
        is InternalServerErrorException -> "InternalServerErrorException"
        is UnauthorizedException -> "UnauthorizedException"
        is ForbiddenException -> "ForbiddenException"
        is NotFoundException -> "NotFoundException"
        is TooManyRequestsException -> "TooManyRequestsException"
        is FiltersOptionsException -> "FiltersOptionsException"
        is ServersQueryException -> "ServersQueryException"
        is FavoriteLimitException -> "FavoriteLimitException"
        is SubscriptionLimitException -> "SubscriptionLimitException"
        is RaidLimitException -> "RaidLimitException"
        is AuthException -> "AuthException"
        is ConnectivityException -> "ConnectivityException"
        is HttpStatusException -> "HttpStatusException"
        is FiltersException -> "FiltersException"
        is RaidsException -> "RaidsException"
        is ServersException -> "ServersException"
        else -> "unknown"
    }
}
