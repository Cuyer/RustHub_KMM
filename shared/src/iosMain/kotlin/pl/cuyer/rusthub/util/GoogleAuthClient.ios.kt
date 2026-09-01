package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * iOS Google sign-in via the host's GoogleSignIn SDK ([IosGoogleAuthBridge]).
 */
actual class GoogleAuthClient {
    actual suspend fun signIn(): GoogleSignInResult =
        suspendCancellableCoroutine<GoogleSignInResult> { cont ->
            IosGoogleAuthBridge.signIn { token, error ->
                if (error != null) Napier.w { "Google sign-in: $error" }
                if (cont.isActive) cont.resume(toResult(token, error))
            }
        }

    /**
     * Neither a token nor an error message is the bridge's cancellation signal
     * (see [IosGoogleAuthBridge]): the user dismissed the sheet, so the caller
     * must stay quiet rather than report a failure.
     */
    private fun toResult(token: String?, error: String?): GoogleSignInResult = when {
        !token.isNullOrBlank() -> GoogleSignInResult.Success(token)
        error == null -> GoogleSignInResult.Cancelled
        else -> GoogleSignInResult.Failed
    }

    actual suspend fun signOut() {
        IosGoogleAuthBridge.signOut()
    }
}
