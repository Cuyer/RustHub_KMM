package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlin.time.Instant

/** Null platform upstream means crossplay; the backend sends it as [CROSSPLAY]. */
enum class ConsolePlatform { PSN, XBL, CROSSPLAY }

enum class ConsoleRegion { NORTH_AMERICA, EUROPE, OCEANIA, ASIA, SOUTH_AMERICA }

enum class ConsoleDifficulty { SOFTCORE, HARDCORE }

/**
 * A Rust Console Edition server from Double Eleven's listing, as `/console/servers`
 * serves it. The source has no player counts, addresses or community wipe dates;
 * players join by searching the name in the game's community browser.
 */
@Immutable
data class ConsoleServer(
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
    /** Map wipe cadence; only officials have one. */
    val wipeSchedule: WipeSchedule? = null,
    val blueprintWipeSchedule: WipeSchedule? = null,
    val monumentCount: Int = 0,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val lastWipeAt: Instant? = null,
    val lastSeenAt: Instant? = null,
    val monuments: List<ConsoleMonument> = emptyList(),
)

@Immutable
data class ConsoleMonument(
    val slug: String,
    val count: Int,
)

@Immutable
data class PagedConsoleServers(
    val servers: List<ConsoleServer>,
    val totalPages: Int,
)

/** The `/console/servers` filters; null leaves a dimension unfiltered. */
@Immutable
data class ConsoleQuery(
    val name: String? = null,
    val region: ConsoleRegion? = null,
    val platform: ConsolePlatform? = null,
    val official: Boolean? = null,
    val teamLimit: Int? = null,
    val pve: Boolean? = null,
    val favouritesOnly: Boolean = false,
)
