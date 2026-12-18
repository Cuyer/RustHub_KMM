package pl.cuyer.rusthub.domain.usecase.electricity

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.domain.repository.electricity.local.PlanSyncCheckpoint

/** What the plans list needs to tell a plan that waits for the cloud from one that is stuck. */
data class PlanSyncStatus(
    val checkpoint: PlanSyncCheckpoint,
    val online: Boolean,
)

/**
 * The sync checkpoint (last attempt, the account's plan limit) with the phone's connectivity.
 * Takes the connectivity flow rather than `ConnectivityObserver`, an expect class tests cannot
 * build; until it reports, the phone counts as online, so the list never waits for it.
 */
class ObserveElectricityPlanSyncUseCase(
    private val store: ElectricityPlanSyncStore,
    private val isConnected: Flow<Boolean>,
) {
    operator fun invoke(): Flow<PlanSyncStatus> = combine(
        store.observeCheckpoint(),
        isConnected.onStart { emit(true) }.distinctUntilChanged(),
        ::PlanSyncStatus,
    )
}
