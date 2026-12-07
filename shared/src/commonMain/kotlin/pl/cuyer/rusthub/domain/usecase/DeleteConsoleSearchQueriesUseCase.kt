package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.repository.search.ConsoleSearchQueryDataSource

class DeleteConsoleSearchQueriesUseCase(
    private val dataSource: ConsoleSearchQueryDataSource
) {
    suspend operator fun invoke() {
        dataSource.clearQueries()
    }

    suspend operator fun invoke(query: String) {
        dataSource.deleteByQuery(query)
    }
}

