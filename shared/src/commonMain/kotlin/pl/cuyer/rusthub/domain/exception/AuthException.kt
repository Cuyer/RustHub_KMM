package pl.cuyer.rusthub.domain.exception

open class AuthException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

class UserAlreadyExistsException(message: String) : AuthException(message)
class InvalidCredentialsException(message: String) : AuthException(message)
class InvalidRefreshTokenException(message: String) : AuthException(message)
class AnonymousUpgradeException(message: String) : AuthException(message)

/**
 * A guest tried to upgrade with an identity — social account or e-mail — that
 * already belongs to a RustHub account. Distinct from [AnonymousUpgradeException]
 * because the remedy differs: sign in to that account rather than "try other
 * credentials".
 */
class AccountAlreadyExistsException(message: String) : AuthException(message)

/** The username chosen for a password upgrade belongs to someone else; the e-mail is free. */
class UsernameTakenException(message: String) : AuthException(message)
class SessionPersistenceException(
    message: String,
    cause: Throwable? = null,
) : AuthException(message, cause)
