package pl.cuyer.rusthub.util

/**
 * Google sign-in.
 *
 * [signIn] reports an outcome rather than a nullable token: dismissing the
 * sheet is a normal user choice, and a caller that cannot tell it apart from a
 * failure ends up showing an error for something the user asked for.
 */
expect class GoogleAuthClient {
    suspend fun signIn(): GoogleSignInResult
    suspend fun signOut()
}

/** Outcome of a [GoogleAuthClient.signIn] attempt. */
sealed interface GoogleSignInResult {
    /** The Google ID token the backend exchanges for a session. */
    data class Success(val idToken: String) : GoogleSignInResult

    /** The user dismissed the sheet. Say nothing — they chose this. */
    data object Cancelled : GoogleSignInResult

    /** Sign-in did not complete; already reported where that was warranted. */
    data object Failed : GoogleSignInResult
}
