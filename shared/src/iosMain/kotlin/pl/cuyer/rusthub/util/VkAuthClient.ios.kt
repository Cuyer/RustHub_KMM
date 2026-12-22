package pl.cuyer.rusthub.util

actual class VkAuthClient {
    actual suspend fun signIn(): VkSignInResult = VkSignInResult.Failed
    actual suspend fun signOut() {}
}
