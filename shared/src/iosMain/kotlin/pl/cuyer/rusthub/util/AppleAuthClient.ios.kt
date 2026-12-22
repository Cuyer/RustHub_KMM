package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

actual class AppleAuthClient {
    actual suspend fun signIn(): AppleSignInResult =
        suspendCancellableCoroutine { continuation ->
            IosAppleAuthBridge.signIn { identityToken, displayName, error ->
                if (error != null) Napier.w { "Apple sign-in failed: $error" }
                if (continuation.isActive) {
                    continuation.resume(toResult(identityToken, displayName, error))
                }
            }
        }

    /** Neither a token nor an error is the bridge's cancellation signal, as with Google. */
    private fun toResult(
        identityToken: String?,
        displayName: String?,
        error: String?,
    ): AppleSignInResult = when {
        !identityToken.isNullOrBlank() -> AppleSignInResult.Success(
            AppleCredential(
                identityToken = identityToken,
                displayName = displayName?.takeIf { it.isNotBlank() },
            ),
        )
        error == null -> AppleSignInResult.Cancelled
        else -> AppleSignInResult.Failed
    }

    /**
     * Apple has no sign-out API — revocation happens in iOS Settings — so
     * clearing local session state is all there is to do, and the auth data
     * source already handles that.
     */
    actual suspend fun signOut() = Unit
}
