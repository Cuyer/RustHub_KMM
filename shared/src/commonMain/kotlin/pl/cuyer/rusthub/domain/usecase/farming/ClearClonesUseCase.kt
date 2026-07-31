package pl.cuyer.rusthub.domain.usecase.farming

import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource

class ClearClonesUseCase(
    private val dataSource: CloneDataSource,
) {
    suspend operator fun invoke() = dataSource.clear()
}
