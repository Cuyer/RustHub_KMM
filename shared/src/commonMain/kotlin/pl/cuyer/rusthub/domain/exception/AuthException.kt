package pl.cuyer.rusthub.domain.exception

open class AuthException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class UserAlreadyExistsException(message: String) : AuthException(message)
class InvalidCredentialsException(message: String) : AuthException(message)
class InvalidRefreshTokenException(message: String) : AuthException(message)
class AnonymousUpgradeException(message: String) : AuthException(message)
class SessionPersistenceException(
    message: String,
    cause: Throwable? = null,
) : AuthException(message, cause)
