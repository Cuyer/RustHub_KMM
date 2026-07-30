package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import pl.cuyer.rusthub.util.AuthLogoutLogger

class ForbiddenResponsePluginConfig {
    internal lateinit var sessionInvalidator: SessionInvalidator
}

val ForbiddenResponsePlugin = createClientPlugin("ForbiddenResponsePlugin", ::ForbiddenResponsePluginConfig) {
    val sessionInvalidator = pluginConfig.sessionInvalidator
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
            sessionInvalidator.logoutIfCurrent(failedAccessToken, "http.forbidden")
        }
    }
}

private fun String.isBusinessForbiddenMutation(method: HttpMethod): Boolean {
    return contains("/favourites/") ||
        contains("/subscriptions/") ||
        (method == HttpMethod.Post && endsWith("/raids")) ||
        (method == HttpMethod.Patch && contains("/raids/"))
}
