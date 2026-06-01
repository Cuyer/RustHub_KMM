package pl.cuyer.rusthub.util

expect class GoogleAuthClient {
    suspend fun getIdToken(): String?
    suspend fun signOut()
}
