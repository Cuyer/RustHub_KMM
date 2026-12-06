package pl.cuyer.rusthub.data.network.console

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.console.mapper.toDomain
import pl.cuyer.rusthub.data.network.console.model.PagedConsoleServersDto
import pl.cuyer.rusthub.data.network.util.BaseApiResponse
import pl.cuyer.rusthub.data.network.util.appendNonNull
import pl.cuyer.rusthub.domain.model.ConsoleQuery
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
                }
            }
        }.map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.toDomain())
                is Result.Error -> result
            }
        }
}
