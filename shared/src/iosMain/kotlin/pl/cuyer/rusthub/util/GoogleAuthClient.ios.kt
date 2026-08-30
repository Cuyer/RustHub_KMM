package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * iOS Google sign-in via the host's GoogleSignIn SDK ([IosGoogleAuthBridge]).
 * Returns the Google ID token the backend exchanges, or null on
 * cancel/failure (the caller surfaces a snackbar either way).
 */
actual class GoogleAuthClient {
    actual suspend fun getIdToken(): String? =
        suspendCancellableCoroutine<String?> { cont ->
            IosGoogleAuthBridge.signIn { token, error ->
                if (error != null) Napier.w { "Google sign-in: $error" }
                if (cont.isActive) cont.resume(token)
            }
        }

    actual suspend fun signOut() {
        IosGoogleAuthBridge.signOut()
    }
}
