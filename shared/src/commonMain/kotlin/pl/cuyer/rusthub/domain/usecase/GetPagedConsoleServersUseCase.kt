package pl.cuyer.rusthub.domain.usecase

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.data.network.console.ConsoleServerPagingSource
import pl.cuyer.rusthub.domain.model.ConsoleQuery
import pl.cuyer.rusthub.domain.model.ConsoleServer
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository

class GetPagedConsoleServersUseCase(
    private val repository: ConsoleServerRepository,
) {
    operator fun invoke(query: ConsoleQuery): Flow<PagingData<ConsoleServer>> =
        Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                // One network page per load, as on the PC list.
                initialLoadSize = PAGE_SIZE,
                prefetchDistance = PAGE_SIZE,
                maxSize = PAGE_SIZE * 8,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = { ConsoleServerPagingSource(repository, query, PAGE_SIZE) },
        ).flow

    private companion object {
        /** Same as the PC server list. */
        const val PAGE_SIZE = 25
    }
}
