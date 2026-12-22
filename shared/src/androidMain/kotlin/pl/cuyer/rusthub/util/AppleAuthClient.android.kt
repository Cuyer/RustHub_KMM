package pl.cuyer.rusthub.util

/**
 * Sign in with Apple is an iOS-only affordance for this app, so the Android
 * actual is inert. [socialAuthProviders] leaves the button off the Android UI;
 * this exists so `commonMain` has an actual to bind to.
 */
actual class AppleAuthClient {
    actual suspend fun signIn(): AppleSignInResult = AppleSignInResult.Failed
    actual suspend fun signOut() = Unit
}
