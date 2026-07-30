package pl.cuyer.rusthub.data.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.util.AuthLogoutLogger
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Clears the local session (delete user + [UserEvent.LoggedOut]) when the
 * server rejects the credentials the app is currently holding. Shared by the
 * bearer-refresh failure path and [ForbiddenResponsePlugin] so both guard the
 * same mutex: concurrent attempts serialize, and late arrivals see the user
 * already deleted (or the token already rotated) and no-op.
 */
internal class SessionInvalidator(
    private val authDataSource: AuthDataSource,
    private val userEventController: UserEventController,
) {
    private val mutex = Mutex()

    suspend fun logoutIfCurrent(failedAccessToken: String?, eventPrefix: String) {
        try {
            mutex.withLock {
                val currentUser = authDataSource.getUserOnce() ?: return
                AuthLogoutLogger.warn(
                    event = "$eventPrefix.evaluate",
                    details = "failedAccess=${AuthLogoutLogger.tokenFingerprint(failedAccessToken)} " +
                        AuthLogoutLogger.userSnapshot(currentUser)
                )
                if (failedAccessToken != currentUser.accessToken) {
                    AuthLogoutLogger.debug("$eventPrefix.skip_stale_response")
                    return
                }
                AuthLogoutLogger.debug("$eventPrefix.delete_user_start")
                authDataSource.deleteUser()
                AuthLogoutLogger.debug("$eventPrefix.delete_user_done")
                withContext(Dispatchers.Main.immediate) {
                    AuthLogoutLogger.debug("$eventPrefix.user_event_logged_out_send")
                    userEventController.sendEvent(UserEvent.LoggedOut)
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AuthLogoutLogger.warn(
                event = "$eventPrefix.failed",
                details = AuthLogoutLogger.throwableSummary(e),
                throwable = e
            )
            CrashReporter.recordException(e)
        }
    }
}
