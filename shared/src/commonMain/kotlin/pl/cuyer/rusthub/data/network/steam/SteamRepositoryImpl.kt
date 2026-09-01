package pl.cuyer.rusthub.data.network.steam

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.domain.model.ServerPlayerCandidate
import pl.cuyer.rusthub.domain.model.ServerPlayerRoster
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterAvailability
import pl.cuyer.rusthub.domain.model.ServerPlayerRosterReason
import pl.cuyer.rusthub.domain.model.SteamPlayerQueryResult
import pl.cuyer.rusthub.domain.model.SteamPlayerSearchResponse
import pl.cuyer.rusthub.domain.model.SteamPlayerSearchStatus
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository

@Serializable
private data class SearchSteamPlayersRequestDto(
    val queries: List<String>,
)

@Serializable
private data class SearchSteamPlayersResponseDto(
    val players: List<SteamPlayerDto> = emptyList(),
    val notFound: List<String> = emptyList(),
    val stale: Boolean = false,
    val refreshQueued: Boolean = false,
    val nextRefreshAt: Long? = null,
    val results: List<SteamPlayerQueryResultDto> = emptyList(),
)

@Serializable
private data class SteamPlayerQueryResultDto(
    val query: String,
    val status: SteamPlayerSearchStatusDto,
    val candidates: List<SteamPlayerDto> = emptyList(),
)

@Serializable
private enum class SteamPlayerSearchStatusDto {
    FOUND,
    AMBIGUOUS,
    NOT_FOUND,
    UNAVAILABLE,
}

@Serializable
private data class SteamPlayerDto(
    @SerialName("steamId") val steamId: String,
    val avatar: String? = null,
    val personaName: String? = null,
    val personaState: Int? = null,
    val lastLogoff: Long? = null,
    val gameId: String? = null,
)

@Serializable
private data class ServerPlayerRosterResponseDto(
    val serverId: Long,
    val availability: ServerPlayerRosterAvailabilityDto,
    val players: List<ServerPlayerCandidateDto> = emptyList(),
    val truncated: Boolean = false,
    /**
     * Absent from any server predating it, and from a rolled-back one. Null is
     * read as TEMPORARILY_UNAVAILABLE, which is the safe assumption: it offers a
     * retry rather than telling the user the server can never be queried.
     */
    val reason: ServerPlayerRosterReasonDto? = null,
)

@Serializable
private enum class ServerPlayerRosterReasonDto {
    NOT_QUERYABLE,
    SERVER_SILENT,
    TEMPORARILY_UNAVAILABLE,
}

@Serializable
private enum class ServerPlayerRosterAvailabilityDto {
    AVAILABLE,
    PARTIAL,
    PRIVATE,
    UNAVAILABLE,
}

@Serializable
private data class ServerPlayerCandidateDto(
    val sourcePlayerId: String,
    val displayName: String,
    val steamId: String? = null,
    val avatar: String? = null,
)

class SteamRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : SteamRepository, BaseApiResponse(json) {
    override fun searchUsers(queries: List<String>): Flow<Result<List<SteamUser>>> {
        return searchUsersWithResults(queries).map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.players)
                is Result.Error -> result
            }
        }
    }

    override fun searchUsersWithResults(
        queries: List<String>
    ): Flow<Result<SteamPlayerSearchResponse>> {
        val normalizedQueries = queries.map { it.trim() }.filter { it.isNotBlank() }
        if (normalizedQueries.isEmpty()) {
            return flowOf(
                Result.Success(
                    SteamPlayerSearchResponse(
                        players = emptyList(),
                        results = emptyList(),
                        stale = false,
                        refreshQueued = false,
                        nextRefreshAt = null,
                    )
                )
            )
        }
        return safeApiCall<SearchSteamPlayersResponseDto> {
            httpClient.post("steam/players/search") {
                setBody(SearchSteamPlayersRequestDto(normalizedQueries))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain(normalizedQueries))
                is Result.Error -> result
            }
        }
    }

    override fun getServerPlayers(serverId: Long): Flow<Result<ServerPlayerRoster>> =
        safeApiCall<ServerPlayerRosterResponseDto> {
            httpClient.get("servers/$serverId/players")
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }

    private fun SteamPlayerDto.toDomain(): SteamUser =
        SteamUser(
            steamId = steamId,
            avatar = avatar.orEmpty(),
            personaName = personaName?.takeIf { it.isNotBlank() } ?: steamId,
            personaState = personaState ?: UNKNOWN_PERSONA_STATE,
            lastLogoff = lastLogoff,
            gameId = gameId,
        )

    private fun SearchSteamPlayersResponseDto.toDomain(
        normalizedQueries: List<String>
    ): SteamPlayerSearchResponse {
        val mappedPlayers = players.map { player -> player.toDomain() }
        val mappedResults = if (results.isNotEmpty()) {
            results.map { result ->
                SteamPlayerQueryResult(
                    query = result.query,
                    status = result.status.toDomain(),
                    candidates = result.candidates.map { candidate -> candidate.toDomain() },
                )
            }
        } else {
            legacyResults(normalizedQueries, mappedPlayers)
        }
        return SteamPlayerSearchResponse(
            players = mappedPlayers,
            results = mappedResults,
            stale = stale,
            refreshQueued = refreshQueued,
            nextRefreshAt = nextRefreshAt,
        )
    }

    private fun SearchSteamPlayersResponseDto.legacyResults(
        normalizedQueries: List<String>,
        mappedPlayers: List<SteamUser>,
    ): List<SteamPlayerQueryResult> {
        val query = normalizedQueries.singleOrNull() ?: return emptyList()
        val status = when {
            notFound.any { it.equals(query, ignoreCase = true) } -> {
                SteamPlayerSearchStatus.NOT_FOUND
            }
            mappedPlayers.isEmpty() -> SteamPlayerSearchStatus.NOT_FOUND
            mappedPlayers.size > 1 -> SteamPlayerSearchStatus.AMBIGUOUS
            else -> SteamPlayerSearchStatus.FOUND
        }
        return listOf(
            SteamPlayerQueryResult(
                query = query,
                status = status,
                candidates = mappedPlayers,
            )
        )
    }

    private fun SteamPlayerSearchStatusDto.toDomain(): SteamPlayerSearchStatus = when (this) {
        SteamPlayerSearchStatusDto.FOUND -> SteamPlayerSearchStatus.FOUND
        SteamPlayerSearchStatusDto.AMBIGUOUS -> SteamPlayerSearchStatus.AMBIGUOUS
        SteamPlayerSearchStatusDto.NOT_FOUND -> SteamPlayerSearchStatus.NOT_FOUND
        SteamPlayerSearchStatusDto.UNAVAILABLE -> SteamPlayerSearchStatus.UNAVAILABLE
    }

    private fun ServerPlayerRosterResponseDto.toDomain(): ServerPlayerRoster =
        ServerPlayerRoster(
            serverId = serverId,
            availability = when (availability) {
                ServerPlayerRosterAvailabilityDto.AVAILABLE ->
                    ServerPlayerRosterAvailability.AVAILABLE
                ServerPlayerRosterAvailabilityDto.PARTIAL ->
                    ServerPlayerRosterAvailability.PARTIAL
                ServerPlayerRosterAvailabilityDto.PRIVATE ->
                    ServerPlayerRosterAvailability.PRIVATE
                ServerPlayerRosterAvailabilityDto.UNAVAILABLE ->
                    ServerPlayerRosterAvailability.UNAVAILABLE
            },
            players = players.map { player ->
                ServerPlayerCandidate(
                    sourcePlayerId = player.sourcePlayerId,
                    displayName = player.displayName,
                    steamId = player.steamId,
                    avatar = player.avatar,
                )
            },
            truncated = truncated,
            // A server that has not shipped `reason` yet, or was rolled back, sends
            // null. Treating that as temporary keeps the retry affordance rather than
            // telling the user the server can never be queried.
            reason = when (reason) {
                ServerPlayerRosterReasonDto.NOT_QUERYABLE ->
                    ServerPlayerRosterReason.NOT_QUERYABLE
                ServerPlayerRosterReasonDto.SERVER_SILENT ->
                    ServerPlayerRosterReason.SERVER_SILENT
                ServerPlayerRosterReasonDto.TEMPORARILY_UNAVAILABLE, null ->
                    ServerPlayerRosterReason.TEMPORARILY_UNAVAILABLE
            },
        )

    private companion object {
        const val UNKNOWN_PERSONA_STATE = -1
    }
}
