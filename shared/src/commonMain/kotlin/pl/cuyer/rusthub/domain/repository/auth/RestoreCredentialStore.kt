package pl.cuyer.rusthub.domain.repository.auth

/** Device-local provider state, deliberately independent of the HTTP/auth graph. */
interface RestoreCredentialStore {
    val isSupported: Boolean
    val packageName: String
    suspend fun shouldRestore(): Boolean
    suspend fun isRegistered(accountId: String): Boolean
    suspend fun create(accountId: String, requestJson: String): RestoreCredentialPayload?
    suspend fun retrieve(requestJson: String): RestoreCredentialPayload?
    suspend fun markRegistered(accountId: String, generation: Long): Boolean
    suspend fun acceptRestoredSession(accountId: String, generation: Long): Boolean
    suspend fun clear()
}

data class RestoreCredentialPayload(val responseJson: String, val generation: Long)

/** Restore Credentials is an Android service; other hosts retain their existing auth. */
object NoRestoreCredentialStore : RestoreCredentialStore {
    override val isSupported = false
    override val packageName = ""
    override suspend fun shouldRestore() = false
    override suspend fun isRegistered(accountId: String) = false
    override suspend fun create(accountId: String, requestJson: String) = null
    override suspend fun retrieve(requestJson: String) = null
    override suspend fun markRegistered(accountId: String, generation: Long) = false
    override suspend fun acceptRestoredSession(accountId: String, generation: Long) = false
    override suspend fun clear() = Unit
}
