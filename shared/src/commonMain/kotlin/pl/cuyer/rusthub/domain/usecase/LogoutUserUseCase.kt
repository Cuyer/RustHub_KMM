package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.CrashReporter
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.util.AuthLogoutLogger

/**
 * Signs out. First gives plan sync [PLAN_SYNC_TIMEOUT] to upload what the phone owes the account
 * ([syncPlansBeforeSignOut]); a plan that does not make it stays on the phone (see
 * `AuthDataSourceImpl.deleteUser`), so a failed or slow sync never blocks the sign-out.
 */
class LogoutUserUseCase(
    private val repository: AuthRepository,
    private val dataSource: AuthDataSource,
    private val syncPlansBeforeSignOut: suspend () -> Unit = {},
) {
    operator fun invoke(): Flow<Result<Unit>> = channelFlow {
        AuthLogoutLogger.debug(
            event = "usecase.logout.invoke",
            details = AuthLogoutLogger.userSnapshot(dataSource.getUserOnce())
        )
        syncPlansQuietly()
        repository.logout().collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    AuthLogoutLogger.debug(
                        event = "usecase.logout.remote_success",
                        details = AuthLogoutLogger.userSnapshot(dataSource.getUserOnce())
                    )
                    try {
                        AuthLogoutLogger.debug("usecase.logout.local_delete_start")
                        dataSource.deleteUser()
                        AuthLogoutLogger.debug(
                            event = "usecase.logout.local_delete_done",
                            details = AuthLogoutLogger.userSnapshot(dataSource.getUserOnce())
                        )
                        send(Result.Success(Unit))
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        AuthLogoutLogger.warn(
                            event = "usecase.logout.local_delete_failed",
                            details = AuthLogoutLogger.throwableSummary(e),
                            throwable = e
                        )
                        CrashReporter.recordException(e)
                        send(Result.Error(e))
                    }
                }

                is Result.Error -> {
                    AuthLogoutLogger.warn(
                        event = "usecase.logout.remote_error",
                        details = AuthLogoutLogger.throwableSummary(result.exception),
                        throwable = result.exception
                    )
                    send(Result.Error(result.exception))
                }
            }
        }
    }

    private suspend fun syncPlansQuietly() {
        try {
            val finished = withTimeoutOrNull(PLAN_SYNC_TIMEOUT) { syncPlansBeforeSignOut() }
            if (finished == null) AuthLogoutLogger.warn("usecase.logout.plan_sync_timeout")
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            AuthLogoutLogger.warn(
                event = "usecase.logout.plan_sync_failed",
                details = AuthLogoutLogger.throwableSummary(e),
            )
        }
    }

    private companion object {
        val PLAN_SYNC_TIMEOUT = 10.seconds
    }
}
