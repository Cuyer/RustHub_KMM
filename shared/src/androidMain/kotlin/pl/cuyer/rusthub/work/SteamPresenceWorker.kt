package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.common.Result as DomainResult
import pl.cuyer.rusthub.domain.usecase.RefreshRaidPresenceUseCase
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.util.SteamPresenceScheduler
import pl.cuyer.rusthub.util.rethrowIfCancellation

class SteamPresenceWorker(
    appContext: Context,
    params: WorkerParameters,
    private val refreshRaidPresenceUseCase: RefreshRaidPresenceUseCase,
) : CoroutineWorker(appContext, params) {

    private val notificationPresenter = NotificationPresenter(appContext)
    private val steamPresenceScheduler = SteamPresenceScheduler(appContext)

    override suspend fun doWork(): Result {
        val refreshResult = runCatching { refreshRaidPresenceUseCase() }
            .getOrElse {
                it.rethrowIfCancellation()
                DomainResult.Error(it)
            }
        return when (val result = refreshResult) {
            is DomainResult.Success -> {
                result.data.notifications.forEach { notification ->
                    notificationPresenter.showRaidPresence(
                        raidName = notification.raidName,
                        playerNames = notification.playerNames,
                        type = notification.type,
                        presenceSummary = notification.presenceSummary,
                    )
                }
                if (result.data.shouldContinueMonitoring) {
                    val lastCheckEpochSeconds = System.currentTimeMillis() / 1000L
                    val nextCheckEpochSeconds =
                        steamPresenceScheduler.scheduleNextPresenceAlarm(force = false)
                    steamPresenceScheduler.recordPresenceMonitoringCheck(
                        lastCheckEpochSeconds = lastCheckEpochSeconds,
                        nextCheckEpochSeconds = nextCheckEpochSeconds,
                    )
                    notificationPresenter.showPresenceMonitoring(
                        lastCheckEpochSeconds = lastCheckEpochSeconds,
                        nextCheckEpochSeconds = nextCheckEpochSeconds,
                    )
                } else {
                    steamPresenceScheduler.cancelPresenceMonitoring()
                }
                Result.success()
            }
            is DomainResult.Error -> {
                val previousTimes = steamPresenceScheduler.getPresenceMonitoringTimes()
                val nextCheckEpochSeconds =
                    steamPresenceScheduler.scheduleNextPresenceAlarm(force = false)
                notificationPresenter.showPresenceMonitoring(
                    lastCheckEpochSeconds = previousTimes.lastCheckEpochSeconds,
                    nextCheckEpochSeconds =
                        nextCheckEpochSeconds ?: previousTimes.nextCheckEpochSeconds,
                )
                Result.retry()
            }
        }
    }
}
