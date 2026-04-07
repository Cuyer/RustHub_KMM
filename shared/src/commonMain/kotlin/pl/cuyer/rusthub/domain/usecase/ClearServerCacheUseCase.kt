package pl.cuyer.rusthub.domain.usecase

import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource

class ClearServerCacheUseCase(
    private val cacheDataSource: ServerQueryCacheDataSource
) {
    suspend operator fun invoke() {
        cacheDataSource.clearAll()
    }
}
