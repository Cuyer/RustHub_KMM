package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.CrashReporter
import kotlinx.coroutines.CancellationException
import pl.cuyer.rusthub.util.AuthLogoutLogger

class LogoutUserUseCase(
    private val repository: AuthRepository,
    private val dataSource: AuthDataSource
) {
    operator fun invoke(): Flow<Result<Unit>> = channelFlow {
        AuthLogoutLogger.debug(
            event = "usecase.logout.invoke",
            details = AuthLogoutLogger.userSnapshot(dataSource.getUserOnce())
        )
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
}
