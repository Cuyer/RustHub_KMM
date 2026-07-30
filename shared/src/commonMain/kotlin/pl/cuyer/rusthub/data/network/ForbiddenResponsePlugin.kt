package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AuthLogoutLogger
import pl.cuyer.rusthub.util.CrashReporter

class ForbiddenResponsePluginConfig {
    lateinit var authDataSource: AuthDataSource
    lateinit var userEventController: UserEventController
}

val ForbiddenResponsePlugin = createClientPlugin("ForbiddenResponsePlugin", ::ForbiddenResponsePluginConfig) {
    val dataSource = pluginConfig.authDataSource
    val userEventController = pluginConfig.userEventController
    // Serializes concurrent logout attempts; late arrivals see the user
    // already deleted (or the token already rotated) and no-op.
    val logoutMutex = Mutex()
    onResponse { response ->
        if (response.status == HttpStatusCode.Forbidden) {
            val path = response.call.request.url.encodedPath
            val method = response.call.request.method
            if (path.isBusinessForbiddenMutation(method)) {
                AuthLogoutLogger.debug(
                    event = "http.forbidden.business_response",
                    details = "method=$method path=$path"
                )
                return@onResponse
            }
            val failedAccessToken = bearerAccessToken(
                response.call.request.headers[HttpHeaders.Authorization]
            )
            AuthLogoutLogger.warn(
                event = "http.forbidden.received",
                details = "path=$path " +
                    "failedAccess=${AuthLogoutLogger.tokenFingerprint(failedAccessToken)}"
            )
            try {
                logoutMutex.withLock {
                    val currentUser = dataSource.getUserOnce() ?: return@withLock
                    AuthLogoutLogger.warn(
                        event = "http.forbidden.evaluate_session_clear",
                        details = AuthLogoutLogger.userSnapshot(currentUser)
                    )
                    if (failedAccessToken != currentUser.accessToken) {
                        AuthLogoutLogger.debug("http.forbidden.skip_stale_response")
                        return@withLock
                    }
                    AuthLogoutLogger.debug("http.forbidden.delete_user_start")
                    dataSource.deleteUser()
                    AuthLogoutLogger.debug("http.forbidden.delete_user_done")
                    withContext(Dispatchers.Main.immediate) {
                        AuthLogoutLogger.debug("http.forbidden.user_event_logged_out_send")
                        userEventController.sendEvent(UserEvent.LoggedOut)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AuthLogoutLogger.warn(
                    event = "http.forbidden.clear_failed",
                    details = AuthLogoutLogger.throwableSummary(e),
                    throwable = e
                )
                CrashReporter.recordException(e)
            }
        }
    }
}

private fun String.isBusinessForbiddenMutation(method: HttpMethod): Boolean {
    return contains("/favourites/") ||
        contains("/subscriptions/") ||
        (method == HttpMethod.Post && endsWith("/raids")) ||
        (method == HttpMethod.Patch && contains("/raids/"))
}
