package pl.cuyer.rusthub.util

/**
 * Bridge between Swift's `AuthenticationServices` and the shared
 * [AppleAuthClient]. Mirrors [IosAppCheckBridge]: Swift installs a handler at
 * launch and the shared module invokes it.
 *
 * `ASAuthorizationController` needs a presentation anchor and a delegate, both
 * of which are far easier to supply from Swift than from Kotlin/Native, so the
 * whole flow lives on the Swift side and only its result crosses the boundary.
 *
 * Expected Swift wiring:
 * ```
 * IosAppleAuthBridge.shared.configure { completion in
 *     // run ASAuthorizationAppleIDProvider request, then:
 *     completion(identityToken, displayName, errorMessage)
 * }
 * ```
 *
 * If [configure] is never called, [signIn] reports "not configured" rather than
 * hanging.
 */
object IosAppleAuthBridge {
    private var handler: (((String?, String?, String?) -> Unit) -> Unit)? = null

    fun configure(handler: (((String?, String?, String?) -> Unit) -> Unit)) {
        this.handler = handler
    }

    internal fun signIn(completion: (String?, String?, String?) -> Unit) {
        val current = handler
        if (current == null) {
            completion(null, null, "Apple auth bridge not configured")
            return
        }
        current(completion)
    }

    internal val isConfigured: Boolean get() = handler != null
}
