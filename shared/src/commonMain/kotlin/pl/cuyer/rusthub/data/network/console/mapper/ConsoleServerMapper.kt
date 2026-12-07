package pl.cuyer.rusthub.data.network.console.mapper

import pl.cuyer.rusthub.data.network.console.model.ConsoleServerDto
import pl.cuyer.rusthub.data.network.console.model.ConsoleTabsDto
import pl.cuyer.rusthub.data.network.console.model.PagedConsoleServersDto
import pl.cuyer.rusthub.domain.model.ConsoleDifficulty
import pl.cuyer.rusthub.domain.model.ConsoleMonument
import pl.cuyer.rusthub.domain.model.ConsolePlatform
import pl.cuyer.rusthub.domain.model.ConsoleRegion
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.model.WipeSchedule

private inline fun <reified E : Enum<E>> String?.toEnumOrNull(): E? =
    this?.let { value -> enumValues<E>().firstOrNull { it.name == value } }

fun ConsoleServerDto.toDomain(): ConsoleServer = ConsoleServer(
    hashId = hashId,
    name = name,
    region = region.toEnumOrNull<ConsoleRegion>(),
    // Only PS and Xbox are single-platform; anything else, including a value
    // this build does not know, is open to both.
    platform = platform.toEnumOrNull<ConsolePlatform>() ?: ConsolePlatform.CROSSPLAY,
    official = official,
    maxPlayers = maxPlayers,
    seed = seed,
    worldSize = worldSize,
    teamLimit = teamLimit,
    pve = pve,
    difficulty = difficulty.toEnumOrNull<ConsoleDifficulty>(),
    gatherRate = gatherRate,
    lootRate = lootRate,
    stackRate = stackRate,
    wipeSchedule = wipeSchedule.toEnumOrNull<WipeSchedule>(),
    blueprintWipeSchedule = blueprintWipeSchedule.toEnumOrNull<WipeSchedule>(),
    monumentCount = monumentCount,
    tags = tags,
    isFavorite = isFavorite,
    lastWipeAt = lastWipeAt,
    nextWipeAt = nextWipeAt,
    lastSeenAt = lastSeenAt,
    monuments = monuments.map { ConsoleMonument(it.slug, it.count) },
)

fun PagedConsoleServersDto.toDomain(): PagedConsoleServers = PagedConsoleServers(
    servers = servers.map { it.toDomain() },
    totalPages = totalPages,
    totalItems = totalItems,
)

fun ConsoleTabsDto.toDomain(): ConsoleTabs = ConsoleTabs(
    wipingSoon = wipingSoon,
    recommended = recommended,
)
