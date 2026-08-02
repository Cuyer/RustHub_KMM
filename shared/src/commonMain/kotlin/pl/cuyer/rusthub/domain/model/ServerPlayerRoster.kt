package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class ServerPlayerRosterAvailability {
    AVAILABLE,
    PARTIAL,
    PRIVATE,
    UNAVAILABLE,
}

@Immutable
data class ServerPlayerCandidate(
    val sourcePlayerId: String,
    val displayName: String,
    val steamId: String?,
)

@Immutable
data class ServerPlayerRoster(
    val serverId: Long,
    val availability: ServerPlayerRosterAvailability,
    val players: List<ServerPlayerCandidate>,
    val truncated: Boolean,
)
