package pl.cuyer.rusthub.data.network.steam

import io.ktor.client.HttpClient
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
import pl.cuyer.rusthub.data.network.util.NetworkConstants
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
)

@Serializable
private data class SteamPlayerDto(
    @SerialName("steamId") val steamId: String,
    val avatar: String? = null,
    val personaName: String? = null,
    val personaState: Int? = null,
    val lastLogoff: Long? = null,
    val gameId: String? = null,
)

class SteamRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : SteamRepository, BaseApiResponse(json) {
    override fun searchUsers(queries: List<String>): Flow<Result<List<SteamUser>>> {
        val normalizedQueries = queries.map { it.trim() }.filter { it.isNotBlank() }
        if (normalizedQueries.isEmpty()) {
            return flowOf(Result.Success(emptyList()))
        }
        return safeApiCall<SearchSteamPlayersResponseDto> {
            httpClient.post(NetworkConstants.BASE_URL + "steam/players/search") {
                setBody(SearchSteamPlayersRequestDto(normalizedQueries))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.players.map { it.toDomain() })
                is Result.Error -> result
            }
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

    private companion object {
        const val UNKNOWN_PERSONA_STATE = -1
    }
}
