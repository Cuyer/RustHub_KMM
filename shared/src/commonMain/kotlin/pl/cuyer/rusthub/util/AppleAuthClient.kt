package pl.cuyer.rusthub.util

/**
 * Sign in with Apple.
 *
 * Apple hands back the user's display name exactly once — during the very first
 * authorization — and never again, so [AppleCredential.displayName] is non-null
 * only on that first sign-in. The caller forwards it to the backend, which
 * stores it; later sign-ins carry the identity token alone.
 *
 * Android has no Apple sign-in, so its actual returns `null`.
 */
expect class AppleAuthClient {
    suspend fun signIn(): AppleCredential?
    suspend fun signOut()
}

data class AppleCredential(
    /** The Apple identity token (a JWT) the backend verifies against Apple's keys. */
    val identityToken: String,
    /** Present only on the user's first authorization. */
    val displayName: String?,
)
