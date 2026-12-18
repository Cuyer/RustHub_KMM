package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Asks for a plan sync when the plans list opens or the app starts: right away when this phone
 * owes the server changes, otherwise only when the last full pull is five minutes old, so
 * opening the list again and again costs no requests.
 */
@OptIn(ExperimentalTime::class)
class RequestElectricityPlanSyncUseCase(
    private val store: ElectricityPlanSyncStore,
    private val scheduler: ElectricityPlanSyncScheduler,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke() {
        val sincePull = clock.now().toEpochMilliseconds() - store.checkpoint().lastPullAtMs
        if (store.hasPendingWork() || sincePull >= PULL_SPACING_MS) scheduler.syncNow()
    }

    private companion object {
        const val PULL_SPACING_MS = 5L * 60L * 1_000L
    }
}
