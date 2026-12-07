package pl.cuyer.rusthub.data.network.console

import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.console.mapper.toDomain
import pl.cuyer.rusthub.data.network.console.model.ConsoleServerDto
import pl.cuyer.rusthub.data.network.console.model.ConsoleTabsDto
import pl.cuyer.rusthub.data.network.console.model.PagedConsoleServersDto
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.data.network.util.appendNonNull
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.domain.model.ConsoleOrder
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

class ConsoleServerClientImpl(
    private val httpClient: HttpClient,
    json: Json,
) : ConsoleServerRepository, BaseApiResponse(json) {
    override fun getConsoleServers(
        page: Int,
        size: Int,
        query: ConsoleQuery,
    ): Flow<Result<PagedConsoleServers>> =
        safeApiCall<PagedConsoleServersDto> {
            httpClient.get("console/servers") {
                url {
                    appendNonNull("page" to page)
                    appendNonNull("size" to size)
                    appendNonNull("name" to query.name?.takeIf { it.isNotBlank() })
                    appendNonNull("region" to query.region?.name)
                    appendNonNull("platform" to query.platform?.name)
                    appendNonNull("official" to query.official)
                    appendNonNull("teamLimit" to query.teamLimit)
                    appendNonNull("pve" to query.pve)
                    when (query.tab) {
                        ConsoleListTab.ALL -> if (query.order == ConsoleOrder.RECOMMENDED) {
                            appendNonNull("order" to query.order.name)
                        }
                        ConsoleListTab.FAVOURITES -> {
                            appendNonNull("favourites" to true)
                            if (query.order == ConsoleOrder.RECOMMENDED) {
                                appendNonNull("order" to query.order.name)
                            }
                        }
                        ConsoleListTab.WIPING_SOON -> appendNonNull("order" to "NEXT_WIPE")
                    }
                }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }

    override fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>> =
        safeApiCall<ConsoleServerDto> {
            httpClient.get("console/servers/$hashId")
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }

    override fun getConsoleTabs(): Flow<Result<ConsoleTabs>> =
        safeApiCall<ConsoleTabsDto> {
            httpClient.get("console/tabs")
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }

    override fun addConsoleFavourite(hashId: String): Flow<Result<Unit>> =
        safeApiCall {
            httpClient.post("console/favourites/$hashId")
        }

    override fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>> =
        safeApiCall {
            httpClient.delete("console/favourites/$hashId")
        }

    override fun recordConsoleJoinIntent(hashId: String): Flow<Result<Unit>> =
        safeApiCall {
            httpClient.post("console/servers/$hashId/join-intent")
        }
}
