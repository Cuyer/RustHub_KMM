package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.ServerInfo
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.repository.server.ServerRepository

class SearchRaidServersUseCase(
    private val repository: ServerRepository,
) {
    operator fun invoke(query: String): Flow<Result<List<ServerInfo>>> =
        repository.getServers(
            page = 0,
            size = RESULT_LIMIT,
            query = ServerQuery(orders = listOf(Order.PLAYER_COUNT)),
            searchQuery = query.trim(),
        ).map { result ->
            when (result) {
                is Result.Success -> Result.Success(result.data.servers)
                is Result.Error -> result
            }
        }

    private companion object {
        const val RESULT_LIMIT = 20
    }
}
