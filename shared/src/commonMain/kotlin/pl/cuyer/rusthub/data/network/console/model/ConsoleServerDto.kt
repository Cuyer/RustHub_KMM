package pl.cuyer.rusthub.data.network.console.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.time.Instant

/**
 * Enum-like fields arrive as strings and are mapped leniently: a value a later
 * backend adds must not fail the whole page for an app that cannot be updated
 * in step.
 */
@Serializable
data class ConsoleServerDto(
    val hashId: String,
    val name: String,
    val region: String? = null,
    val platform: String? = null,
    val official: Boolean = false,
    val maxPlayers: Int? = null,
    val seed: Long? = null,
    val worldSize: Int? = null,
    val teamLimit: Int? = null,
    val pve: Boolean = false,
    val difficulty: String? = null,
    val gatherRate: Double? = null,
    val lootRate: Double? = null,
    val stackRate: Double? = null,
    val wipeSchedule: String? = null,
    val blueprintWipeSchedule: String? = null,
    val monumentCount: Int = 0,
    val tags: List<String> = emptyList(),
    @SerialName("is_favorite") val isFavorite: Boolean = false,
    @SerialName("last_wipe_at") val lastWipeAt: Instant? = null,
    @SerialName("next_wipe_at") val nextWipeAt: Instant? = null,
    @SerialName("last_seen_at") val lastSeenAt: Instant? = null,
    val monuments: List<ConsoleMonumentDto> = emptyList(),
)

@Serializable
data class ConsoleMonumentDto(
    val slug: String,
    val count: Int,
)

@Serializable
data class ConsoleTabsDto(
    @SerialName("wiping_soon") val wipingSoon: Boolean = false,
    val recommended: Boolean = false,
)

@Serializable
data class PagedConsoleServersDto(
    val servers: List<ConsoleServerDto>,
    @SerialName("total_pages")
    val totalPages: Int,
    @SerialName("total_items")
    val totalItems: Int? = null,
)
