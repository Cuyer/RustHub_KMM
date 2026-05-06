package pl.cuyer.rusthub.data.network

private val PublicAuthPaths = setOf(
    "/auth/register",
    "/auth/login",
    "/auth/anonymous",
    "/auth/google",
    "/auth/vk",
    "/auth/email-exists",
    "/auth/forgot-password",
    "/auth/refresh",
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
