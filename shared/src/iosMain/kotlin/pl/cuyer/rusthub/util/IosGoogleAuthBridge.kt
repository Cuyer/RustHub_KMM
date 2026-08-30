package pl.cuyer.rusthub.util

/**
 * Bridge to Swift's GoogleSignIn SDK, mirroring [IosAppleAuthBridge]: the
 * host installs handlers at launch, the shared [GoogleAuthClient] invokes
 * them. GIDSignIn needs a presenting view controller, which is easier to
 * supply from Swift.
 */
object IosGoogleAuthBridge {
    private var signInHandler: (((String?, String?) -> Unit) -> Unit)? = null
    private var signOutHandler: (() -> Unit)? = null

    fun configure(
        signIn: (((String?, String?) -> Unit) -> Unit),
        signOut: () -> Unit,
    ) {
        signInHandler = signIn
        signOutHandler = signOut
    }

    internal fun signIn(completion: (String?, String?) -> Unit) {
        val current = signInHandler
        if (current == null) {
            completion(null, "Google auth bridge not configured")
            return
        }
        current(completion)
    }

    internal fun signOut() {
        signOutHandler?.invoke()
    }
}
