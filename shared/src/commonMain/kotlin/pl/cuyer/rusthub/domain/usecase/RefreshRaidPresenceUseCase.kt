package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary
import pl.cuyer.rusthub.domain.model.grantsAdFreeAccess
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class RefreshRaidPresenceUseCase(
    private val raidDataSource: RaidDataSource,
    private val steamPresenceDataSource: SteamPresenceDataSource,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val recordSteamPresenceUseCase: RecordSteamPresenceUseCase,
    private val pruneSteamPresenceUseCase: PruneSteamPresenceUseCase,
    private val getActiveSubscriptionUseCase: GetActiveSubscriptionUseCase,
) {
    suspend operator fun invoke(
        nowSeconds: Long = Clock.System.now().epochSeconds,
    ): Result<RefreshRaidPresenceResult> {
        val raids = runCatching { raidDataSource.observeRaids().first() }
            .getOrElse {
                it.rethrowIfCancellation()
                return Result.Error(it)
            }
        val trackedRaids = raids.filter { it.shouldTrackPresence(nowSeconds) }
        if (trackedRaids.isEmpty()) {
            return Result.Success(RefreshRaidPresenceResult(shouldContinueMonitoring = false))
        }

        val canSendPresenceAlerts = runCatching {
            when (val subscription = getActiveSubscriptionUseCase().first()) {
                is Result.Success -> subscription.data.grantsAdFreeAccess()
                is Result.Error -> {
                    subscription.exception.rethrowIfCancellation()
                    false
                }
            }
        }.getOrElse {
            it.rethrowIfCancellation()
            false
        }

        val steamIds = trackedRaids.flatMap { it.steamIds }.distinct()
        if (steamIds.isEmpty()) {
            return Result.Success(RefreshRaidPresenceResult(shouldContinueMonitoring = false))
        }

        return when (val result = searchSteamUserUseCase(steamIds).first()) {
            is Result.Success -> {
                val availabilityBySteamId = result.data.associate { user ->
                    user.steamId to user.personaState.toAvailability()
                }
                val notificationsByRaid =
                    linkedMapOf<Pair<String, NotificationType>, LinkedHashSet<String>>()
                result.data.forEach { user ->
                    val availability = availabilityBySteamId[user.steamId] ?: OFFLINE_AVAILABILITY
                    trackedRaids.asSequence()
                        .filter { raid -> user.steamId in raid.steamIds }
                        .forEach { raid ->
                            val previousAvailability = steamPresenceDataSource
                                .getRaidPresenceAlertAvailability(raid.id, user.steamId)
                            val notificationType = previousAvailability
                                ?.toNotificationType(currentAvailability = availability)
                            if (
                                canSendPresenceAlerts &&
                                notificationType != null &&
                                raid.isNotificationEnabled(notificationType)
                            ) {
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

                val presenceSummaryByRaid = trackedRaids.associate { raid ->
                    raid.id to raid.toPresenceSummary(availabilityBySteamId)
                }
                recordSteamPresenceUseCase(
                    users = result.data,
                    recordedAtEpochSeconds = nowSeconds,
                )
                pruneSteamPresenceUseCase(nowSeconds - PRUNE_WINDOW_SECONDS)

                val notifications = notificationsByRaid.mapNotNull { (key, playerNames) ->
                    val (raidId, type) = key
                    val raid = trackedRaids.firstOrNull { it.id == raidId } ?: return@mapNotNull null
                    RaidPresenceNotification(
                        raidId = raid.id,
                        raidName = raid.name,
                        playerNames = playerNames.toList(),
                        type = type,
                        presenceSummary = presenceSummaryByRaid.getValue(raid.id),
                    )
                }
                Result.Success(
                    RefreshRaidPresenceResult(
                        shouldContinueMonitoring = true,
                        notifications = notifications,
                    )
                )
            }
            is Result.Error -> {
                result.exception.rethrowIfCancellation()
                Result.Error(result.exception)
            }
        }
    }

    private companion object {
        const val PRUNE_WINDOW_SECONDS: Long = 7L * 24L * 3600L
    }
}

data class RefreshRaidPresenceResult(
    val shouldContinueMonitoring: Boolean,
    val notifications: List<RaidPresenceNotification> = emptyList(),
)

data class RaidPresenceNotification(
    val raidId: String,
    val raidName: String,
    val playerNames: List<String>,
    val type: NotificationType,
    val presenceSummary: RaidPresenceSummary,
)

@OptIn(ExperimentalTime::class)
private fun Raid.shouldTrackPresence(nowSeconds: Long): Boolean {
    val raidSeconds = dateTime.toInstant(TimeZone.currentSystemDefault()).epochSeconds
    return raidSeconds > nowSeconds &&
        steamIds.isNotEmpty()
}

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

private fun Raid.toPresenceSummary(
    availabilityBySteamId: Map<String, Int>,
): RaidPresenceSummary {
    val distinctSteamIds = steamIds.distinct()
    val onlineCount = distinctSteamIds.count { steamId ->
        availabilityBySteamId[steamId] == ONLINE_AVAILABILITY
    }
    val totalCount = distinctSteamIds.size
    return RaidPresenceSummary(
        onlineCount = onlineCount,
        offlineCount = totalCount - onlineCount,
        totalCount = totalCount,
    )
}

private const val OFFLINE_AVAILABILITY = 0
private const val ONLINE_AVAILABILITY = 1
