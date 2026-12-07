package pl.cuyer.rusthub.data.local.payload

import database.ConsoleServerEntity
import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.domain.model.ConsoleDifficulty
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.WipeSchedule
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/**
 * A cached console server: every [ConsoleServer] field except `isFavorite`, which lives in
 * `consoleServerEntity.favourite` so a follow changes one column instead of the blob. Times are
 * ISO-8601 strings, as in the PC payloads.
 */
@Serializable
data class ConsoleServerPayload(
    val hashId: String,
    val name: String,
    val region: ConsoleRegion? = null,
    val platform: ConsolePlatform,
    val official: Boolean = false,
    val maxPlayers: Int? = null,
    val seed: Long? = null,
    val worldSize: Int? = null,
    val teamLimit: Int? = null,
    val pve: Boolean = false,
    val difficulty: ConsoleDifficulty? = null,
    val gatherRate: Double? = null,
    val lootRate: Double? = null,
    val stackRate: Double? = null,
    val wipeSchedule: WipeSchedule? = null,
    val blueprintWipeSchedule: WipeSchedule? = null,
    val monumentCount: Int = 0,
    val tags: List<String> = emptyList(),
    val lastWipeAt: String? = null,
    val nextWipeAt: String? = null,
    val lastSeenAt: String? = null,
    val monuments: List<ConsoleMonumentPayload> = emptyList(),
)

@Serializable
data class ConsoleMonumentPayload(
    val slug: String,
    val count: Int,
)

/**
 * How long a forecast stays live after its time; mirrors the backend's
 * `ConsoleWipeForecast.LIVE_GRACE`, which stops sending it after that.
 */
private val ForecastLiveGrace = 2.hours

fun ConsoleServer.toPayload(): ConsoleServerPayload = ConsoleServerPayload(
    hashId = hashId,
    name = name,
    region = region,
    platform = platform,
    official = official,
    maxPlayers = maxPlayers,
    seed = seed,
    worldSize = worldSize,
    teamLimit = teamLimit,
    pve = pve,
    difficulty = difficulty,
    gatherRate = gatherRate,
    lootRate = lootRate,
    stackRate = stackRate,
    wipeSchedule = wipeSchedule,
    blueprintWipeSchedule = blueprintWipeSchedule,
    monumentCount = monumentCount,
    tags = tags,
    lastWipeAt = lastWipeAt?.toString(),
    nextWipeAt = nextWipeAt?.toString(),
    lastSeenAt = lastSeenAt?.toString(),
    monuments = monuments.map { ConsoleMonumentPayload(slug = it.slug, count = it.count) },
)

/** A cached forecast outlives its time offline, so one past the live grace reads as absent. */
fun ConsoleServerPayload.toDomain(isFavorite: Boolean, now: Instant): ConsoleServer = ConsoleServer(
    hashId = hashId,
    name = name,
    region = region,
    platform = platform,
    official = official,
    maxPlayers = maxPlayers,
    seed = seed,
    worldSize = worldSize,
    teamLimit = teamLimit,
    pve = pve,
    difficulty = difficulty,
    gatherRate = gatherRate,
    lootRate = lootRate,
    stackRate = stackRate,
    wipeSchedule = wipeSchedule,
    blueprintWipeSchedule = blueprintWipeSchedule,
    monumentCount = monumentCount,
    tags = tags,
    isFavorite = isFavorite,
    lastWipeAt = lastWipeAt?.let(Instant::parse),
    nextWipeAt = nextWipeAt?.let(Instant::parse)?.takeIf { it > now - ForecastLiveGrace },
    lastSeenAt = lastSeenAt?.let(Instant::parse),
    monuments = monuments.map { ConsoleMonument(slug = it.slug, count = it.count) },
)

fun ConsoleServer.toEntity(cachedAt: Instant): ConsoleServerEntity = ConsoleServerEntity(
    hash_id = hashId,
    favourite = if (isFavorite) 1L else 0L,
    cached_at = cachedAt.toEpochMilliseconds(),
    name = name,
    payload = PayloadJson.encodeToString(toPayload()),
)

fun ConsoleServerEntity.toDomain(now: Instant): ConsoleServer =
    PayloadJson.decodeFromString<ConsoleServerPayload>(payload)
        .toDomain(isFavorite = favourite != 0L, now = now)
