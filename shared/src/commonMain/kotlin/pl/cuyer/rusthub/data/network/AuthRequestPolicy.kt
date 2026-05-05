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
