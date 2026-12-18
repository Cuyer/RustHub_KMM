package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * Asks for a plan sync when the plans list opens, the app starts or the account changes: right
 * away when this phone owes the server changes or its plans were last synced with another
 * account ([currentAccountId], null when unknown), otherwise only when the last full pull is
 * five minutes old, so opening the list again and again costs no requests.
 */
@OptIn(ExperimentalTime::class)
class RequestElectricityPlanSyncUseCase(
    private val store: ElectricityPlanSyncStore,
    private val scheduler: ElectricityPlanSyncScheduler,
    private val clock: Clock = Clock.System,
    private val currentAccountId: suspend () -> String? = { null },
) {
    suspend operator fun invoke() {
        val checkpoint = store.checkpoint()
        val account = currentAccountId()
        val newAccount = account != null && account != checkpoint.ownerId
        val sincePull = clock.now().toEpochMilliseconds() - checkpoint.lastPullAtMs
        if (newAccount || store.hasPendingWork() || sincePull >= PULL_SPACING_MS) {
            scheduler.syncNow()
        }
    }

    private companion object {
        const val PULL_SPACING_MS = 5L * 60L * 1_000L
    }
}
