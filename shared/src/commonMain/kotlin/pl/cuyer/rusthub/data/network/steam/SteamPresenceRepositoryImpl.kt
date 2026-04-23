package pl.cuyer.rusthub.data.network.steam

import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.data.network.util.NetworkConstants
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceRepository

@Serializable
private data class SteamPresenceQueryRequestDto(
    val steamIds: List<String>,
    val fromEpochSeconds: Long,
    val toEpochSeconds: Long,
)

@Serializable
private data class SteamPresenceQueryResponseDto(
    val entries: List<SteamPresenceEntryDto> = emptyList(),
    val stale: Boolean = false,
    val refreshQueued: Boolean = false,
    val nextRefreshAt: Long? = null,
)

@Serializable
private data class SteamPresenceEntryDto(
    val steamId: String,
    val hourEpochSeconds: Long,
    val personaState: Int,
    val recordedAtEpochSeconds: Long,
)

class SteamPresenceRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : SteamPresenceRepository, BaseApiResponse(json) {
    override fun getPresence(
        steamIds: List<String>,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<Result<List<SteamPresenceEntry>>> {
        val normalizedIds = steamIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (normalizedIds.isEmpty()) {
            return flowOf(Result.Success(emptyList()))
        }
        return safeApiCall<SteamPresenceQueryResponseDto> {
            httpClient.post(NetworkConstants.BASE_URL + "steam/presence/query") {
                setBody(
                    SteamPresenceQueryRequestDto(
                        steamIds = normalizedIds,
                        fromEpochSeconds = fromEpochSeconds,
                        toEpochSeconds = toEpochSeconds,
                    )
                )
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.entries.map { it.toDomain() })
                is Result.Error -> result
            }
        }
    }

    private fun SteamPresenceEntryDto.toDomain(): SteamPresenceEntry =
        SteamPresenceEntry(
            steamId = steamId,
            hourEpochSeconds = hourEpochSeconds,
            personaState = personaState,
            recordedAtEpochSeconds = recordedAtEpochSeconds,
        )
}
