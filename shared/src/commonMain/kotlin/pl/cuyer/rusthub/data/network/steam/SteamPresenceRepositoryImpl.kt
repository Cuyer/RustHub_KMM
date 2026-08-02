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
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceRepository
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceResult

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
    // Defaulted on purpose: a backend that predates the aggregate omits these entirely.
    val onlineQuarters: List<Int> = emptyList(),
    val sampleCount: Int = 0,
)

class SteamPresenceRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : SteamPresenceRepository, BaseApiResponse(json) {
    override fun getPresence(
        steamIds: List<String>,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<Result<SteamPresenceResult>> {
        val normalizedIds = steamIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (normalizedIds.isEmpty()) {
            return flowOf(Result.Success(EMPTY_RESULT))
        }
        return safeApiCall<SteamPresenceQueryResponseDto> {
            httpClient.post("steam/presence/query") {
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
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
    }

    private fun SteamPresenceQueryResponseDto.toDomain(): SteamPresenceResult =
        SteamPresenceResult(
            entries = entries.map { it.toDomain() },
            stale = stale,
            refreshQueued = refreshQueued,
            nextRefreshAt = nextRefreshAt,
        )

    private fun SteamPresenceEntryDto.toDomain(): SteamPresenceEntry =
        SteamPresenceEntry(
            steamId = steamId,
            hourEpochSeconds = hourEpochSeconds,
            personaState = personaState,
            recordedAtEpochSeconds = recordedAtEpochSeconds,
            // Defensive: the renderer indexes bits 0..3, so anything else would be a silent
            // out-of-range shift.
            onlineQuarters = onlineQuarters.filter { it in 0..3 }.distinct().sorted(),
            sampleCount = sampleCount,
        )

    private companion object {
        /**
         * Nothing was asked of the backend, so it made no claim about coverage either — the flags
         * stay false rather than implying a refresh is on its way.
         */
        val EMPTY_RESULT = SteamPresenceResult(
            entries = emptyList(),
            stale = false,
            refreshQueued = false,
            nextRefreshAt = null,
        )
    }
}
