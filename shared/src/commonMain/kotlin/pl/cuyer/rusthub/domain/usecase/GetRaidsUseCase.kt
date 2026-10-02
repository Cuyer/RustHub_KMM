package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.raid.RaidRepository
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource

class GetRaidsUseCase(
    private val repository: RaidRepository,
    private val local: RaidDataSource,
    private val reconcile: ReconcileRaidRemindersUseCase,
) {
    operator fun invoke(): Flow<Result<List<Raid>>> = flow {
        val previous = local.observeRaids().first()
        emitAll(repository.getRaids().onEach { result ->
            if (result is Result.Success) reconcile(previous)
        })
    }
}
