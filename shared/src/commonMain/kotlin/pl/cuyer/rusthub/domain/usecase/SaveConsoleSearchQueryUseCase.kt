package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.model.SearchQuery
import pl.cuyer.rusthub.domain.repository.search.ConsoleSearchQueryDataSource

class SaveConsoleSearchQueryUseCase(
    private val dataSource: ConsoleSearchQueryDataSource
) {
    suspend operator fun invoke(query: SearchQuery) {
        dataSource.upsertQuery(query)
    }
}

