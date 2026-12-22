package pl.cuyer.rusthub.util

/**
 * Sign in with Apple.
 *
 * Apple hands back the user's display name exactly once — during the very first
 * authorization — and never again, so [AppleCredential.displayName] is non-null
 * only on that first sign-in. The caller forwards it to the backend, which
 * stores it; later sign-ins carry the identity token alone.
 *
 * Android has no Apple sign-in, so its actual always answers [AppleSignInResult.Failed].
 */
expect class AppleAuthClient {
    suspend fun signIn(): AppleSignInResult
    suspend fun signOut()
}

data class AppleCredential(
    /** The Apple identity token (a JWT) the backend verifies against Apple's keys. */
    val identityToken: String,
    /** Present only on the user's first authorization. */
    val displayName: String?,
)

/** Outcome of an [AppleAuthClient.signIn] attempt; the same three as [GoogleSignInResult]. */
sealed interface AppleSignInResult {
    data class Success(val credential: AppleCredential) : AppleSignInResult

    /** The user dismissed the sheet. Say nothing — they chose this. */
    data object Cancelled : AppleSignInResult

    data object Failed : AppleSignInResult
}
