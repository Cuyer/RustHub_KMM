package pl.cuyer.rusthub.data.network.steam

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository
import pl.cuyer.rusthub.util.rethrowIfCancellation

@Serializable
private data class ResolveVanityResponseDto(val response: ResolveVanityDto)

@Serializable
private data class ResolveVanityDto(val success: Int, val steamid: String? = null)

@Serializable
private data class PlayerSummariesResponseDto(val response: PlayersDto)

@Serializable
private data class CommunitySearchResponseDto(
    val success: Int,
    val html: String = "",
)

@Serializable
private data class PlayersDto(val players: List<PlayerDto>)

@Serializable
private data class PlayerDto(
    @SerialName("steamid") val steamId: String,
    @SerialName("avatarfull") val avatar: String,
    @SerialName("personaname") val personaName: String,
    @SerialName("personastate") val personaState: Int,
    @SerialName("lastlogoff") val lastLogoff: Long? = null,
    @SerialName("gameid") val gameId: String? = null,
)

class SteamRepositoryImpl(
    private val httpClient: HttpClient,
    json: Json,
) : SteamRepository, BaseApiResponse(json) {
    override fun searchUsers(apiKey: String, queries: List<String>): Flow<Result<List<SteamUser>>> {
        return flow {
            val queryResults = coroutineScope {
                queries.map { query ->
                    async { resolveQuerySteamIds(apiKey, query) }
                }.awaitAll()
            }
            val ids = queryResults.toOrderedSteamIds()
            if (ids.isEmpty()) {
                emit(Result.Success(emptyList()))
            } else {
                val order = ids.withIndex().associate { (index, id) -> id to index }
                emit(
                    when (val result = getPlayers(apiKey, ids).first()) {
                        is Result.Success -> Result.Success(
                            result.data.sortedBy { order[it.steamId] ?: Int.MAX_VALUE }
                        )
                        is Result.Error -> result
                    }
                )
            }
        }
    }

    private suspend fun resolveQuerySteamIds(
        apiKey: String,
        rawQuery: String,
    ): SteamSearchIds {
        val query = rawQuery.normalizeSteamQuery()
        if (query.isBlank()) return SteamSearchIds()

        query.extractSteamId64()?.let { return SteamSearchIds(exact = listOf(it)) }

        val exact = query.vanityCandidate()?.let { vanity ->
            when (val idResult = resolveVanity(apiKey, vanity).first()) {
                is Result.Success -> idResult.data
                is Result.Error -> null
            }
        }
        val publicIds = if (query.isPlainProfileNameSearch()) {
            searchPublicSteamUsers(query)
        } else {
            emptyList()
        }
        return SteamSearchIds(
            exact = listOfNotNull(exact),
            public = publicIds,
        )
    }

    private suspend fun searchPublicSteamUsers(query: String): List<String> {
        return runCatching {
            val bootstrapResponse = httpClient.get(STEAM_COMMUNITY_SEARCH_USERS_URL) {
                parameter("text", query)
            }
            val bootstrapHtml = bootstrapResponse.bodyAsText()
            val sessionId = SteamCommunitySearchParser.parseSessionId(bootstrapHtml)
                ?: return@runCatching emptyList()

            val response = httpClient.get(STEAM_COMMUNITY_SEARCH_AJAX_URL) {
                parameter("text", query)
                parameter("filter", "users")
                parameter("sessionid", sessionId)
                parameter("steamid_user", "false")
                parameter("page", "1")
                header(HttpHeaders.Cookie, "sessionid=$sessionId")
                header("X-Requested-With", "XMLHttpRequest")
                header("Referer", STEAM_COMMUNITY_SEARCH_USERS_URL)
            }.body<CommunitySearchResponseDto>()

            if (response.success == 1) {
                SteamCommunitySearchParser.parseSteamIds(
                    html = response.html,
                    limit = MAX_PUBLIC_PROFILE_RESULTS,
                )
            } else {
                emptyList()
            }
        }.getOrElse {
            it.rethrowIfCancellation()
            emptyList()
        }
    }

    private fun resolveVanity(apiKey: String, name: String): Flow<Result<String>> {
        return safeApiCall<ResolveVanityResponseDto> {
            httpClient.get("https://api.steampowered.com/ISteamUser/ResolveVanityURL/v1/") {
                parameter("key", apiKey)
                parameter("vanityurl", name)
            }
        }.map { result ->
            when (result) {
                is Result.Success -> {
                    val steamId = result.data.response.steamid
                    if (steamId != null) Result.Success(steamId)
                    else Result.Error(Exception("Not found"))
                }
                is Result.Error -> result
            }
        }
    }

    private fun getPlayers(apiKey: String, steamIds: List<String>): Flow<Result<List<SteamUser>>> {
        return safeApiCall<PlayerSummariesResponseDto> {
            httpClient.get("https://api.steampowered.com/ISteamUser/GetPlayerSummaries/v2/") {
                parameter("key", apiKey)
                parameter("steamids", steamIds.joinToString(","))
            }
        }.map { result ->
            when (result) {
                is Result.Success -> {
                    val players = result.data.response.players.map { it.toSteamUser() }
                    Result.Success(players)
                }
                is Result.Error -> result
            }
        }
    }

    private fun PlayerDto.toSteamUser() = SteamUser(
        steamId = steamId,
        avatar = avatar,
        personaName = personaName,
        personaState = personaState,
        lastLogoff = lastLogoff,
        gameId = gameId,
    )

    private fun List<SteamSearchIds>.toOrderedSteamIds(): List<String> {
        val exactIds = linkedSetOf<String>()
        val publicIds = linkedSetOf<String>()
        forEach { result ->
            exactIds += result.exact
            result.public.forEach { id ->
                if (publicIds.size < MAX_PUBLIC_PROFILE_RESULTS) {
                    publicIds += id
                }
            }
        }
        return (exactIds + publicIds.filterNot { it in exactIds }).toList()
    }

    private fun String.normalizeSteamQuery(): String {
        return trim()
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
    }

    private fun String.extractSteamId64(): String? {
        if (all { it.isDigit() }) return this
        return STEAM_PROFILE_URL_REGEX.find(this)?.groupValues?.getOrNull(1)
    }

    private fun String.vanityCandidate(): String? {
        return STEAM_ID_URL_REGEX.find(this)?.groupValues?.getOrNull(1)
            ?: takeIf { isPlainProfileNameSearch() }
    }

    private fun String.isPlainProfileNameSearch(): Boolean {
        return isNotBlank() &&
            !all { it.isDigit() } &&
            !contains("/") &&
            !startsWith("http", ignoreCase = true)
    }

    private data class SteamSearchIds(
        val exact: List<String> = emptyList(),
        val public: List<String> = emptyList(),
    )

    private companion object {
        const val MAX_PUBLIC_PROFILE_RESULTS = 20
        const val STEAM_COMMUNITY_SEARCH_USERS_URL = "https://steamcommunity.com/search/users/"
        const val STEAM_COMMUNITY_SEARCH_AJAX_URL =
            "https://steamcommunity.com/search/SearchCommunityAjax"
        val STEAM_PROFILE_URL_REGEX =
            Regex(
                """(?:https?://)?(?:www\.)?steamcommunity\.com/profiles/(\d+)""",
                RegexOption.IGNORE_CASE,
            )
        val STEAM_ID_URL_REGEX =
            Regex(
                """(?:https?://)?(?:www\.)?steamcommunity\.com/id/([^/?#]+)""",
                RegexOption.IGNORE_CASE,
            )
    }
}
