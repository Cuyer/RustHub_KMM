package pl.cuyer.rusthub.work

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import pl.cuyer.rusthub.common.Result as DomainResult
import pl.cuyer.rusthub.domain.usecase.RefreshRaidPresenceUseCase
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.util.SteamPresenceScheduler
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class SteamPresenceForegroundService : Service(), KoinComponent {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var notificationPresenter: NotificationPresenter
    private lateinit var steamPresenceScheduler: SteamPresenceScheduler

    override fun onCreate() {
        super.onCreate()
        notificationPresenter = NotificationPresenter(this)
        steamPresenceScheduler = SteamPresenceScheduler(this)
        notificationPresenter.createDefaultChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        serviceScope.launch {
            runPresenceSync(startId)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf(startId)
    }

    private fun startAsForeground() {
        val times = steamPresenceScheduler.getPresenceMonitoringTimes()
        val notification = notificationPresenter.presenceMonitoringNotification(
            lastCheckEpochSeconds = times.lastCheckEpochSeconds,
            nextCheckEpochSeconds = times.nextCheckEpochSeconds,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NotificationPresenter.PRESENCE_MONITORING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(
                NotificationPresenter.PRESENCE_MONITORING_NOTIFICATION_ID,
                notification,
            )
        }
    }

    @OptIn(ExperimentalTime::class)
    private suspend fun runPresenceSync(startId: Int) {
        val useCase = resolveUseCase()
        val nowSeconds = Clock.System.now().epochSeconds
        if (useCase == null) {
            steamPresenceScheduler.schedule()
            removeForegroundNotification()
            stopSelfResult(startId)
            return
        }

        var keepMonitoringNotification = false
        val refreshResult = runCatching { useCase(nowSeconds) }
            .getOrElse {
                it.rethrowIfCancellation()
                DomainResult.Error(it)
            }
        when (val result = refreshResult) {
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
                    steamPresenceScheduler.schedule()
                    val nextCheckEpochSeconds =
                        steamPresenceScheduler.scheduleNextPresenceAlarm(force = true)
                    steamPresenceScheduler.recordPresenceMonitoringCheck(
                        lastCheckEpochSeconds = nowSeconds,
                        nextCheckEpochSeconds = nextCheckEpochSeconds,
                    )
                    notificationPresenter.showPresenceMonitoring(
                        lastCheckEpochSeconds = nowSeconds,
                        nextCheckEpochSeconds = nextCheckEpochSeconds,
                    )
                    keepMonitoringNotification = true
                } else {
                    steamPresenceScheduler.cancelPresenceMonitoring()
                }
            }
            is DomainResult.Error -> {
                val previousTimes = steamPresenceScheduler.getPresenceMonitoringTimes()
                steamPresenceScheduler.schedule()
                val nextCheckEpochSeconds =
                    steamPresenceScheduler.scheduleNextPresenceAlarm(force = true)
                notificationPresenter.showPresenceMonitoring(
                    lastCheckEpochSeconds = previousTimes.lastCheckEpochSeconds,
                    nextCheckEpochSeconds =
                        nextCheckEpochSeconds ?: previousTimes.nextCheckEpochSeconds,
                )
                keepMonitoringNotification = true
            }
        }
        if (keepMonitoringNotification) {
            detachForegroundNotification()
        } else {
            removeForegroundNotification()
        }
        stopSelfResult(startId)
    }

    private suspend fun resolveUseCase(): RefreshRaidPresenceUseCase? {
        (application as? RustHubApplication)?.koinReady?.await()
        return runCatching { get<RefreshRaidPresenceUseCase>() }.getOrNull()
    }

    private fun detachForegroundNotification() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
    }

    private fun removeForegroundNotification() {
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        const val ACTION_SYNC_NOW = "pl.cuyer.rusthub.action.SYNC_STEAM_PRESENCE"
    }
}
