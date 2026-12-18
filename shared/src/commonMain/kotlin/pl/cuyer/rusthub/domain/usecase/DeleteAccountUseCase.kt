package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.CrashReporter
import kotlinx.coroutines.CancellationException

/**
 * Deletes the account on the server, then everything it left on the phone, electricity plans
 * included ([clearPlans]): the player asked for the data to go, synced or not.
 */
class DeleteAccountUseCase(
    private val repository: AuthRepository,
    private val dataSource: AuthDataSource,
    private val clearPlans: suspend () -> Unit = {},
) {
    operator fun invoke(password: String): Flow<Result<Unit>> = channelFlow {
        repository.deleteAccount(password).collectLatest { result ->
            when (result) {
                is Result.Success -> {
                    try {
                        dataSource.deleteUser()
                        clearPlansQuietly()
                        send(Result.Success(Unit))
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        CrashReporter.recordException(e)
                        send(Result.Error(e))
                    }
                }

                is Result.Error -> send(Result.Error(result.exception))
            }
        }
    }

    // The server account is gone already: a local failure must not report the deletion failed.
    private suspend fun clearPlansQuietly() {
        try {
            clearPlans()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            CrashReporter.recordException(e)
        }
    }
}
