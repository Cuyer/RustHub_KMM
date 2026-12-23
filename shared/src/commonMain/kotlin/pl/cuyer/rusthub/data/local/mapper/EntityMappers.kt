@file:OptIn(ExperimentalTime::class)

package pl.cuyer.rusthub.data.local.mapper

import database.ConsoleSearchQueryEntity
import database.FiltersEntity
import database.FiltersOptionsEntity
import database.ItemEntity
import database.ItemSearchQueryEntity
import database.MonumentEntity
import database.MonumentSearchQueryEntity
import database.RaidEntity
import database.SearchQueryEntity
import database.ServerEntity
import database.UserEntity
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import pl.cuyer.rusthub.data.local.model.DifficultyEntity
import pl.cuyer.rusthub.data.local.model.FlagEntity
import pl.cuyer.rusthub.data.local.model.LanguageEntity
import pl.cuyer.rusthub.data.local.model.MapsEntity
import pl.cuyer.rusthub.data.local.model.OrderEntity
import pl.cuyer.rusthub.data.local.model.RegionEntity
import pl.cuyer.rusthub.data.local.model.ServerFilterEntity
import pl.cuyer.rusthub.data.local.model.ServerStatusEntity
import pl.cuyer.rusthub.data.local.model.WipeScheduleEntity
import pl.cuyer.rusthub.data.local.model.WipeTypeEntity
import pl.cuyer.rusthub.data.local.payload.FiltersPayload
import pl.cuyer.rusthub.data.local.payload.ServerDetailPayload
import pl.cuyer.rusthub.data.local.payload.ServerListPayload
import pl.cuyer.rusthub.data.local.secure.SecureTokens
import pl.cuyer.rusthub.domain.model.AccountDurability
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.CctvCamera
import pl.cuyer.rusthub.domain.model.Difficulty
import pl.cuyer.rusthub.domain.model.FiltersOptions
import pl.cuyer.rusthub.domain.model.Flag
import pl.cuyer.rusthub.domain.model.ItemCategory
import pl.cuyer.rusthub.domain.model.ItemSummary
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Maps
import pl.cuyer.rusthub.domain.model.Mining
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.ReferenceMechanics
import pl.cuyer.rusthub.domain.model.MonumentAttributes
import pl.cuyer.rusthub.domain.model.MonumentNpc
import pl.cuyer.rusthub.domain.model.MonumentPuzzle
import pl.cuyer.rusthub.domain.model.MonumentSpawns
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.RentingType
import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.ServerStatus
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.domain.model.User
import pl.cuyer.rusthub.domain.model.VendingShop
import pl.cuyer.rusthub.domain.model.WipeSchedule
import pl.cuyer.rusthub.domain.model.WipeType
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Pojedyncza instancja Json do (de)serializacji bloków [serverEntity.list_payload],
 *  [serverEntity.detail_payload] i [filtersEntity.payload]. `ignoreUnknownKeys`
 *  pozwala dorzucać nowe pola do payloadów bez migracji.
 *
 *  `coerceInputValues` robi to samo dla wartości: enum zapisany przez starszy
 *  build, którego już nie ma (np. `filter = "WIPING_SOON"`), wraca jako default
 *  pola zamiast wysadzić dekodowanie i zabrać ze sobą całą listę serwerów.
 */
val PayloadJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    coerceInputValues = true
}

fun DifficultyEntity?.toDomain(): Difficulty? = this?.let { Difficulty.valueOf(it.name) }
fun Difficulty?.toEntity(): DifficultyEntity? = this?.let { DifficultyEntity.valueOf(it.name) }

fun FlagEntity?.toDomain(): Flag? = this?.let { Flag.valueOf(it.name) }
fun Flag?.toEntity(): FlagEntity? = this?.let { FlagEntity.valueOf(it.name) }

fun MapsEntity?.toDomain(): Maps? = this?.let { Maps.valueOf(it.name) }
fun Maps?.toEntity(): MapsEntity? = this?.let { MapsEntity.valueOf(it.name) }

fun RegionEntity?.toDomain(): Region? = this?.let { Region.valueOf(it.name) }
fun Region?.toEntity(): RegionEntity? = this?.let { RegionEntity.valueOf(it.name) }

fun WipeScheduleEntity?.toDomain(): WipeSchedule? = this?.let { WipeSchedule.valueOf(it.name) }
fun WipeSchedule?.toEntity(): WipeScheduleEntity? = this?.let { WipeScheduleEntity.valueOf(it.name) }

fun OrderEntity?.toDomain(): Order? = this?.let { Order.valueOf(it.name) }
fun Order?.toEntity(): OrderEntity? = this?.let { OrderEntity.valueOf(it.name) }

fun ServerStatusEntity?.toDomain(): ServerStatus? = this?.let { ServerStatus.valueOf(it.name) }
fun ServerStatus?.toEntity(): ServerStatusEntity? =
    this?.let { ServerStatusEntity.valueOf(it.name) }

fun ServerFilterEntity?.toDomain(): ServerFilter? = this?.let { ServerFilter.valueOf(it.name) }
fun ServerFilter?.toEntity(): ServerFilterEntity? = this?.let { ServerFilterEntity.valueOf(it.name) }

fun WipeTypeEntity?.toDomain(): WipeType? = this?.let { WipeType.valueOf(it.name) }
fun WipeType?.toEntity(): WipeTypeEntity? = this?.let { WipeTypeEntity.valueOf(it.name) }

fun LanguageEntity?.toDomain(): Language = this?.let { Language.valueOf(it.name) } ?: Language.ENGLISH
fun Language?.toEntity(): LanguageEntity? = this?.let { LanguageEntity.valueOf(it.name) }

fun ItemSearchQueryEntity.toDomain(): SearchQuery {
    return SearchQuery(
        id = id,
        query = query,
        timestamp = Instant.parse(timestamp)
    )
}

fun MonumentSearchQueryEntity.toDomain(): SearchQuery {
    return SearchQuery(
        id = id,
        query = query,
        timestamp = Instant.parse(timestamp)
    )
}

fun ConsoleSearchQueryEntity.toDomain(): SearchQuery {
    return SearchQuery(
        id = id,
        query = query,
        timestamp = Instant.parse(timestamp)
    )
}

// ============================================================================
// ServerInfo <-> serverEntity (slim columns + JSON blobs)
// ============================================================================

/**
 * Wyciąga z [ServerInfo] tylko te pola, które trzymamy w `list_payload`.
 * Reszta idzie do [ServerInfo.toDetailPayload].
 */
fun ServerInfo.toListPayload(): ServerListPayload = ServerListPayload(
    wipe = wipe?.toString(),
    ranking = ranking,
    modded = modded,
    playerCount = playerCount,
    serverCapacity = serverCapacity,
    mapName = mapName,
    cycle = cycle,
    isOfficial = isOfficial,
    difficulty = difficulty,
    wipeSchedule = wipeSchedule,
    wipeType = wipeType,
)

fun ServerInfo.toDetailPayload(): ServerDetailPayload = ServerDetailPayload(
    maxGroup = maxGroup,
    region = region,
    mapImage = mapImage,
    description = description,
    blueprints = blueprints,
    kits = kits,
    decay = decay,
    upkeep = upkeep,
    rates = rates,
    seed = seed,
    mapSize = mapSize,
    monuments = monuments,
    averageFps = averageFps,
    pve = pve,
    website = website,
    isPremium = isPremium,
    mapUrl = mapUrl,
    headerImage = headerImage,
    nextWipe = nextWipe?.toString(),
    nextMapWipe = nextMapWipe?.toString(),
)

/**
 * Składa [ServerInfo] z chudych kolumn + obu payloadów. Jeśli `detail_payload`
 * jest `NULL` (np. wiersz utworzony tylko po stronie listy), pola detalu
 * pozostają jako `null` — UI sobie z tym poradzi, tak jak dziś z brakującymi
 * polami z serwera.
 */
fun ServerEntity.toServerInfo(): ServerInfo {
    val list = PayloadJson.decodeFromString<ServerListPayload>(list_payload)
    val detail = detail_payload?.let { PayloadJson.decodeFromString<ServerDetailPayload>(it) }
    return ServerInfo(
        id = id,
        name = name,
        wipe = list.wipe?.let { Instant.parse(it) },
        ranking = list.ranking,
        modded = list.modded,
        playerCount = list.playerCount,
        serverCapacity = list.serverCapacity,
        mapName = list.mapName,
        cycle = list.cycle,
        serverFlag = server_flag.toDomain(),
        region = detail?.region,
        maxGroup = detail?.maxGroup,
        difficulty = list.difficulty,
        wipeSchedule = list.wipeSchedule,
        isOfficial = list.isOfficial,
        serverIp = server_ip,
        mapImage = detail?.mapImage,
        description = detail?.description,
        serverStatus = server_status.toDomain(),
        wipeType = list.wipeType,
        blueprints = detail?.blueprints,
        kits = detail?.kits,
        decay = detail?.decay,
        upkeep = detail?.upkeep,
        rates = detail?.rates,
        seed = detail?.seed,
        mapSize = detail?.mapSize,
        monuments = detail?.monuments,
        averageFps = detail?.averageFps,
        pve = detail?.pve,
        website = detail?.website,
        isPremium = detail?.isPremium,
        mapUrl = detail?.mapUrl,
        headerImage = detail?.headerImage,
        isFavorite = favourite == 1L,
        isSubscribed = subscribed == 1L,
        nextWipe = detail?.nextWipe?.let { Instant.parse(it) },
        nextMapWipe = detail?.nextMapWipe?.let { Instant.parse(it) },
    )
}

// ============================================================================
// ServerQuery <-> filtersEntity (id, payload)
// ============================================================================

fun ServerQuery.toPayload(): FiltersPayload = FiltersPayload(
    ranking = ranking,
    modded = modded,
    playerCount = playerCount,
    map = map,
    flag = flag,
    region = region,
    groupLimit = groupLimit,
    difficulty = difficulty,
    wipeSchedule = wipeSchedule,
    official = official,
    verified = verified,
    orders = orders.takeIf { it.isNotEmpty() },
    filter = filter,
    defaultsVersion = FILTER_DEFAULTS_VERSION,
)

fun FiltersPayload.toServerQuery(): ServerQuery = ServerQuery(
    ranking = ranking,
    modded = modded,
    playerCount = playerCount,
    map = map,
    flag = flag,
    region = region,
    groupLimit = groupLimit,
    difficulty = difficulty,
    wipeSchedule = wipeSchedule,
    official = official,
    verified = verified,
    // Payloads written before multi-sort carry a single legacy `order`.
    orders = orders ?: order?.let { listOf(it) } ?: emptyList(),
    filter = filter,
)

/**
 * Older builds stored the "Wiping soon" chip as `filter = WIPING_SOON` and left
 * `order` alone. That constant is gone — `coerceInputValues` on [PayloadJson]
 * turns it back into the [ServerFilter.ALL] default — so the chip's meaning has
 * to be carried over by hand, otherwise everyone on it silently lands on the
 * All tab with the default sort after updating.
 *
 * A row saved before the list opened on the top 500 takes that cap over only
 * when nothing was picked in it. Whoever set a filter keeps seeing what they set.
 */
fun FiltersEntity.toServerQuery(): ServerQuery {
    val element = PayloadJson.parseToJsonElement(payload)
    val stored = PayloadJson.decodeFromJsonElement<FiltersPayload>(element)
    val query = stored.toServerQuery()

    val storedFilter = (element as? JsonObject)
        ?.get("filter")
        ?.let { (it as? JsonPrimitive)?.contentOrNull }

    return when {
        storedFilter == LEGACY_WIPING_SOON_FILTER ->
            query.copy(orders = listOf(Order.NEXT_WIPE), filter = ServerFilter.ALL)
        stored.defaultsVersion < FILTER_DEFAULTS_VERSION &&
            query.copy(filter = ServerFilter.ALL) == ServerQuery() ->
            query.copy(ranking = ServerQuery.Default.ranking)
        else -> query
    }
}

private const val LEGACY_WIPING_SOON_FILTER = "WIPING_SOON"

/** Raise it with [ServerQuery.Default], so rows saved under the old defaults can be told apart. */
private const val FILTER_DEFAULTS_VERSION = 1

fun FiltersOptionsEntity?.toDomain(): FiltersOptions {
    return this?.let { Json.decodeFromString<FiltersOptions>(it.options) }
        ?: FiltersOptions(emptyList(), 0, 0, 0, emptyList(), emptyList(), emptyList(), emptyList())
}

fun SearchQueryEntity.toDomain(): SearchQuery = SearchQuery(id, query, Instant.parse(timestamp))

// ============================================================================
// User <-> userEntity (+ SecureTokens, bo tokeny żyją poza bazą)
// ============================================================================

fun UserEntity.toUser(tokens: SecureTokens): User = User(
    email = email,
    username = username,
    accessToken = tokens.accessToken,
    refreshToken = tokens.refreshToken,
    obfuscatedId = tokens.obfuscatedId,
    provider = AuthProvider.valueOf(provider),
    subscribed = subscribed == 1L,
    emailConfirmed = email_confirmed == 1L,
    // null is a real third state - the server has not reported durability for this
    // row yet - and must round-trip as Unknown rather than collapsing into Expiring.
    accountDurability = when (anon_durable) {
        null -> AccountDurability.Unknown
        1L -> AccountDurability.Permanent
        else -> AccountDurability.Expiring
    },
    anonymousExpiresAt = anon_expires_at?.let {
        runCatching { Instant.parse(it) }.getOrNull()
    },
)


fun ItemEntity.toItemSummary(): ItemSummary {
    return ItemSummary(
        id = id,
        name = name,
        shortName = short_name,
        image = image,
        categories = categories?.split(",")?.mapNotNull {
            runCatching { ItemCategory.valueOf(it) }.getOrNull()
        }?.toImmutableList() ?: persistentListOf(),
        description = description
    )
}

fun MonumentEntity.toMonument(json: Json): Monument {
    return Monument(
        name = name,
        slug = slug,
        iconUrl = iconUrl,
        mapUrls = mapUrls?.let {
            json.decodeFromString(ListSerializer(String.serializer()), it)
        },
        attributes = attributes?.let { json.decodeFromString(MonumentAttributes.serializer(), it) },
        spawns = spawns?.let { json.decodeFromString(MonumentSpawns.serializer(), it) },
        cctvCameras = cctv_cameras?.let {
            json.decodeFromString(ListSerializer(CctvCamera.serializer()), it)
        },
        usableEntities = usable_entities?.let {
            json.decodeFromString(ListSerializer(UsableEntity.serializer()), it)
        },
        blockers = blockers?.let {
            json.decodeFromString(ListSerializer(UsableEntity.serializer()), it)
        },
        npcs = npcs?.let {
            json.decodeFromString(ListSerializer(MonumentNpc.serializer()), it)
        },
        vendingMachines = vending_machines?.let {
            json.decodeFromString(ListSerializer(VendingShop.serializer()), it)
        },
        renting = renting?.let {
            json.decodeFromString(ListSerializer(RentingType.serializer()), it)
        },
        mining = mining?.let { json.decodeFromString(Mining.serializer(), it) },
        puzzles = puzzles?.let {
            json.decodeFromString(ListSerializer(MonumentPuzzle.serializer()), it)
        },
        mechanics = mechanics?.let {
            runCatching { json.decodeFromString<ReferenceMechanics>(it) }.getOrNull()
        },
        language = language.toDomain(),
    )
}

fun RaidEntity.toRaid(): Raid {
    return Raid(
        id = id,
        name = name,
        // The LocalDateTime fallback is required, not defensive: every row already on a device
        // predates the instant format, and a bare Instant.parse on those would throw inside
        // observeRaids() and break the raid screens for the whole installed base on upgrade.
        // Legacy rows self-heal on the next successful sync.
        dateTime = runCatching { Instant.parse(dateTime) }
            .map { it.toLocalDateTime(TimeZone.currentSystemDefault()) }
            .getOrElse { LocalDateTime.parse(dateTime) },
        steamIds = steamIds.split(",").filter { it.isNotBlank() }.toImmutableList(),
        description = description,
        raidStartReminderEnabled = raidStartReminderEnabled == 1L,
        presenceOfflineToOnlineEnabled = presenceOfflineToOnlineEnabled == 1L,
        presenceOnlineToOfflineEnabled = presenceOnlineToOfflineEnabled == 1L,
    )
}
