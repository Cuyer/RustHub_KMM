package pl.cuyer.rusthub.data.network

/**
 * Endpoints that authenticate by body, not by bearer. No Authorization header
 * is sent to them, no access token is refreshed on their behalf, and a 401
 * from them (wrong password, dead refresh token) is a final answer rather than
 * a reason to rotate credentials and try again.
 */
private val PublicAuthPaths = setOf(
    "/auth/register",
    "/auth/login",
    "/auth/anonymous",
    "/auth/google",
    "/auth/apple",
    "/auth/vk",
    "/auth/email-exists",
    "/auth/forgot-password",
    "/auth/refresh",
    "/auth/restore/authentication/options",
    "/auth/restore/authentication/verify",
)

internal fun shouldSendBearerToken(path: String): Boolean {
    val normalizedPath = if (path.startsWith("/")) path else "/$path"
    return normalizedPath !in PublicAuthPaths
}

internal fun bearerAccessToken(authorizationHeader: String?): String? {
    val header = authorizationHeader?.trim().orEmpty()
    if (!header.startsWith("Bearer ", ignoreCase = true)) return null
    return header.substringAfter(' ').takeIf { it.isNotBlank() }
}
