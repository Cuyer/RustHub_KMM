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
    /** Cache-only enrichment from the backend; null for names nobody has resolved yet. */
    val avatar: String? = null,
)

/**
 * Why a roster is not [ServerPlayerRosterAvailability.AVAILABLE], sized to the three
 * renderings the picker needs rather than to every condition the server distinguishes.
 */
@Immutable
enum class ServerPlayerRosterReason {
    /** Structural. Retrying cannot help, so no retry is offered. */
    NOT_QUERYABLE,

    /** The server is addressable but said nothing. A retry may work. */
    SERVER_SILENT,

    /** Our side, or an unusable answer. Retryable. */
    TEMPORARILY_UNAVAILABLE,
}

@Immutable
data class ServerPlayerRoster(
    val serverId: Long,
    val availability: ServerPlayerRosterAvailability,
    val players: List<ServerPlayerCandidate>,
    val truncated: Boolean,
    /** Null on AVAILABLE, PARTIAL and PRIVATE - those are verdicts, not failures. */
    val reason: ServerPlayerRosterReason? = null,
)
