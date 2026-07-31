package pl.cuyer.rusthub.domain.usecase.farming

import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource

class UpsertCloneUseCase(
    private val dataSource: CloneDataSource,
) {
    suspend operator fun invoke(clone: CloneEntry) {
        dataSource.upsert(clone)
    }
}
