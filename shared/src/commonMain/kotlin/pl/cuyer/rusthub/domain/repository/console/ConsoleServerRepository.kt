package pl.cuyer.rusthub.domain.repository.console

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers

interface ConsoleServerRepository {
    /** One page, numbered from 0 like `/servers`. */
    fun getConsoleServers(page: Int, size: Int, query: ConsoleQuery): Flow<Result<PagedConsoleServers>>
    fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>>
    fun getConsoleTabs(): Flow<Result<ConsoleTabs>>
    fun addConsoleFavourite(hashId: String): Flow<Result<Unit>>
    fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>>
    fun recordConsoleJoinIntent(hashId: String): Flow<Result<Unit>>
}
