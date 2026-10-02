package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.usecase.GetRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.ReconcileRaidRemindersUseCase
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation

/** Local recovery never waits for connectivity. Remote sync repairs a restored empty cache. */
class RaidReminderWork(
    private val auth: AuthSessionDataSource,
    private val getRaids: GetRaidsUseCase,
    private val reconcile: ReconcileRaidRemindersUseCase,
) : BackgroundWork {
    suspend fun restoreLocal(): BackgroundWorkResult = guarded {
        reconcile()
        BackgroundWorkResult.SUCCESS
    }

    override suspend fun run(): BackgroundWorkResult = guarded {
        reconcile()
        if (auth.getUserOnce() == null) BackgroundWorkResult.SUCCESS
        else when (getRaids().first()) {
            is Result.Success -> BackgroundWorkResult.SUCCESS
            is Result.Error -> BackgroundWorkResult.RETRY
        }
    }

    private suspend fun guarded(block: suspend () -> BackgroundWorkResult): BackgroundWorkResult =
        try {
            block()
        } catch (e: Exception) {
            e.rethrowIfCancellation()
            CrashReporter.recordException(e)
            BackgroundWorkResult.RETRY
        }
}
