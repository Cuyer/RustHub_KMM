package pl.cuyer.rusthub.domain.usecase.farming

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource

class ObserveClonesUseCase(
    private val dataSource: CloneDataSource,
) {
    operator fun invoke(): Flow<List<CloneEntry>> = dataSource.observeClones()
}
