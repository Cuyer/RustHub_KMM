package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.model.ConsoleTabs
import pl.cuyer.rusthub.domain.model.PagedConsoleServers
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

/** Answers the details and tabs requests with whatever the test sets. */
internal class FakeConsoleServerRepository : ConsoleServerRepository {
    var server: Result<ConsoleServer> = Result.Error(IllegalStateException("not set"))
    var tabs: Result<ConsoleTabs> = Result.Error(IllegalStateException("not set"))

    override fun getConsoleServer(hashId: String): Flow<Result<ConsoleServer>> = flowOf(server)
    override fun getConsoleTabs(): Flow<Result<ConsoleTabs>> = flowOf(tabs)
    override fun getConsoleServers(page: Int, size: Int, query: ConsoleQuery): Flow<Result<PagedConsoleServers>> =
        throw UnsupportedOperationException()
    override fun addConsoleFavourite(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
    override fun removeConsoleFavourite(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
    override fun recordConsoleJoinIntent(hashId: String): Flow<Result<Unit>> = throw UnsupportedOperationException()
}
