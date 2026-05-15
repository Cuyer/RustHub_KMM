package pl.cuyer.rusthub.util

actual class GoogleAuthClient {
    actual suspend fun getIdToken(): String? = null
    actual suspend fun signOut() {}
}
