package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.CrashReporter

/**
 * Re-arms raid start reminders after a reboot or an app update.
 *
 * Android clears every AlarmManager alarm on reboot, and there is no
 * server-side fallback for this notification — `raidStartReminderEnabled` is
 * persisted by the backend but never read there, so the local alarm is the only
 * delivery mechanism. Without this the reminder silently never fires, on a
 * Pro-gated feature.
 */
class RaidAlarmRestoreWorker(
    appContext: Context,
    params: WorkerParameters,
    private val raidDataSource: RaidDataSource,
    private val alarmScheduler: AlarmScheduler,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            raidDataSource.observeRaids().first()
                .filter { it.raidStartReminderEnabled }
                // AlarmScheduler.schedule() already ignores past trigger times,
                // so expired raids need no filtering here.
                .forEach(alarmScheduler::schedule)
            Result.success()
        }.getOrElse { throwable ->
            CrashReporter.recordException(throwable)
            Result.retry()
        }
    }
}
