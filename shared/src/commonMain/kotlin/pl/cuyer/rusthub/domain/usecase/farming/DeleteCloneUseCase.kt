package pl.cuyer.rusthub.domain.usecase.farming

import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource

class DeleteCloneUseCase(
    private val dataSource: CloneDataSource,
) {
    suspend operator fun invoke(id: String) {
        dataSource.delete(id)
    }
}
