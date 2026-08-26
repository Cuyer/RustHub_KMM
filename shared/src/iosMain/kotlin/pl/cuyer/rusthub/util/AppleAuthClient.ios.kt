package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

actual class AppleAuthClient {
    actual suspend fun signIn(): AppleCredential? =
        suspendCancellableCoroutine { continuation ->
            IosAppleAuthBridge.signIn { identityToken, displayName, error ->
                if (continuation.isActive) {
                    if (identityToken.isNullOrBlank()) {
                        Napier.w { "Apple sign-in failed: ${error ?: "no identity token"}" }
                        continuation.resume(null)
                    } else {
                        continuation.resume(
                            AppleCredential(
                                identityToken = identityToken,
                                displayName = displayName?.takeIf { it.isNotBlank() },
                            ),
                        )
                    }
                }
            }
        }

    /**
     * Apple has no sign-out API — revocation happens in iOS Settings — so
     * clearing local session state is all there is to do, and the auth data
     * source already handles that.
     */
    actual suspend fun signOut() = Unit
}
