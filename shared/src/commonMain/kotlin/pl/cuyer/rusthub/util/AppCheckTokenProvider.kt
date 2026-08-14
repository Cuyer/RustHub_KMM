package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.AppCheckTokenResult

/**
 * Provides Firebase App Check tokens.
 *
 * Returns [AppCheckTokenResult] rather than a nullable token so a failure
 * arrives with the reason attached. The provider deliberately does not surface
 * anything to the user itself: it runs on every outgoing request, including
 * background sync, and the caller is the only one that knows whether a person
 * is waiting on this request.
 */
expect class AppCheckTokenProvider() {
    suspend fun currentToken(): AppCheckTokenResult
}
