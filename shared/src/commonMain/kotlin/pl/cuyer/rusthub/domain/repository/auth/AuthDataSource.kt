package pl.cuyer.rusthub.domain.repository.auth

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.User

interface AuthDataSource : AuthSessionDataSource {
    suspend fun deleteUser()

    /**
     * Drops everything cached for the current account — servers, filters,
     * search history, favourite and subscription sync queues, raids and their
     * alarms, Steam data — while leaving the session itself in place. For
     * switching accounts: what one account cached must not surface under the
     * next, and a sign-in that then fails leaves the old session intact with
     * a cache the next sync rebuilds from the server.
     */
    suspend fun clearLocalUserData()
    fun getUser(): Flow<User?>

    suspend fun updateEmailConfirmed(confirmed: Boolean)

    suspend fun updateSubscribed(subscribed: Boolean)
}
