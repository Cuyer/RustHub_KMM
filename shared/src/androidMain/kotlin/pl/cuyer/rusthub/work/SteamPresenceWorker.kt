package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.common.Result as DomainResult
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.usecase.PruneSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.RecordSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.util.NotificationPresenter
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class SteamPresenceWorker(
    appContext: Context,
    params: WorkerParameters,
    private val raidDataSource: RaidDataSource,
    private val steamPresenceDataSource: SteamPresenceDataSource,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val recordSteamPresenceUseCase: RecordSteamPresenceUseCase,
    private val pruneSteamPresenceUseCase: PruneSteamPresenceUseCase,
) : CoroutineWorker(appContext, params) {

    private val notificationPresenter = NotificationPresenter(appContext)

    override suspend fun doWork(): Result {
        val raids = runCatching { raidDataSource.observeRaids().first() }
            .getOrElse { return Result.retry() }
        val steamIds = raids.flatMap { it.steamIds }.distinct()
        if (steamIds.isEmpty()) return Result.success()

        val nowSeconds = Clock.System.now().epochSeconds
        return when (val result = searchSteamUserUseCase(steamIds).first()) {
            is DomainResult.Success -> {
                val notificationsByRaid = linkedMapOf<Pair<String, NotificationType>, LinkedHashSet<String>>()
                result.data.forEach { user ->
                    val availability = user.personaState.toAvailability()
                    raids.asSequence()
                        .filter { raid -> raid.isUpcoming(nowSeconds) && user.steamId in raid.steamIds }
                        .forEach { raid ->
                            val previousAvailability = steamPresenceDataSource
                                .getRaidPresenceAlertAvailability(raid.id, user.steamId)
                            val notificationType = previousAvailability
                                ?.toNotificationType(currentAvailability = availability)
                            if (notificationType != null && raid.isNotificationEnabled(notificationType)) {
                                notificationsByRaid
                                    .getOrPut(raid.id to notificationType) { linkedSetOf() }
                                    .add(user.personaName.ifBlank { user.steamId })
                            }
                            steamPresenceDataSource.upsertRaidPresenceAlertAvailability(
                                raidId = raid.id,
                                steamId = user.steamId,
                                availability = availability,
                                recordedAtEpochSeconds = nowSeconds,
                            )
                        }
                }
                recordSteamPresenceUseCase(
                    users = result.data,
                    recordedAtEpochSeconds = nowSeconds,
                )
                notificationsByRaid.forEach { (key, playerNames) ->
                    val (raidId, type) = key
                    val raid = raids.firstOrNull { it.id == raidId } ?: return@forEach
                    notificationPresenter.showRaidPresence(
                        raidName = raid.name,
                        playerNames = playerNames.toList(),
                        type = type,
                    )
                }
                // keep ~7 days of history
                pruneSteamPresenceUseCase(nowSeconds - PRUNE_WINDOW_SECONDS)
                Result.success()
            }
            is DomainResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val PRUNE_WINDOW_SECONDS: Long = 7L * 24L * 3600L
    }
}

@OptIn(ExperimentalTime::class)
private fun Raid.isUpcoming(nowSeconds: Long): Boolean =
    dateTime.toInstant(TimeZone.currentSystemDefault()).epochSeconds > nowSeconds

private fun Raid.isNotificationEnabled(type: NotificationType): Boolean = when (type) {
    NotificationType.RaidPresenceOnline -> presenceOfflineToOnlineEnabled
    NotificationType.RaidPresenceOffline -> presenceOnlineToOfflineEnabled
    NotificationType.MapWipe,
    NotificationType.Wipe -> false
}

private fun Int.toNotificationType(currentAvailability: Int): NotificationType? {
    return when {
        this == OFFLINE_AVAILABILITY && currentAvailability == ONLINE_AVAILABILITY ->
            NotificationType.RaidPresenceOnline
        this == ONLINE_AVAILABILITY && currentAvailability == OFFLINE_AVAILABILITY ->
            NotificationType.RaidPresenceOffline
        else -> null
    }
}

private fun Int.toAvailability(): Int = when (this) {
    1, 2, 5, 6 -> ONLINE_AVAILABILITY
    0, 3, 4 -> OFFLINE_AVAILABILITY
    else -> OFFLINE_AVAILABILITY
}

private const val OFFLINE_AVAILABILITY = 0
private const val ONLINE_AVAILABILITY = 1
