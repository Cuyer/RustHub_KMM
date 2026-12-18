package pl.cuyer.rusthub.data.sync.background

import kotlinx.coroutines.delay
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanSyncOutcome
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityPlanSyncRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.util.CrashReporter
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * One plan sync run: pushes what changed on this phone and pulls what changed elsewhere, in
 * paced requests, until both sides agree (docs/superpowers/specs/
 * 2026-12-18-electricity-plan-sync-design.md §6.3).
 *
 * [paceMs] keeps a full upload of 100 plans well under the backend's 60 requests a minute;
 * [maxRequests] ends a run that never settles, and the host retries it with backoff.
 * [onRejected] reports how many plans a refused request held: counts only, never content.
 */
@OptIn(ExperimentalTime::class)
class ElectricityPlanSyncWork(
    private val authDataSource: AuthDataSource,
    private val repository: ElectricityPlanSyncRepository,
    private val store: ElectricityPlanSyncStore,
    private val clock: Clock = Clock.System,
    private val paceMs: Long = 1_000,
    private val maxRequests: Int = 40,
    private val onRejected: (planCount: Int) -> Unit = ::reportRejectedBatch,
) : BackgroundWork {

    override suspend fun run(): BackgroundWorkResult {
        val owner = authDataSource.getUserOnce()?.obfuscatedId
            ?: return BackgroundWorkResult.SUCCESS
        val epoch = store.adoptAccount(owner)
        repeat(maxRequests) { request ->
            if (request > 0) delay(paceMs)
            val pushed = store.nextPush(MAX_PUSH_ENTRIES, MAX_PUSH_BYTES)
            val cursor = store.checkpoint().cursor
            val outcome = repository.sync(cursor, pushed.map { it.entry })
            // The account signed out, switched or was deleted while the request was out.
            if (store.syncEpoch() != epoch) return BackgroundWorkResult.SUCCESS
            when (outcome) {
                is PlanSyncOutcome.Page -> {
                    val page = outcome.page
                    store.applyResults(pushed, page.results, epoch)
                    store.applyChanges(page.changes, epoch)
                    store.finishPage(
                        cursor = page.cursor,
                        hasMore = page.hasMore,
                        livePlans = page.livePlans,
                        limit = page.limit,
                        nowMs = clock.now().toEpochMilliseconds(),
                        epoch = epoch,
                    )
                    if (!page.hasMore && !store.hasPendingWork()) {
                        store.markAttempt(failed = false, epoch = epoch)
                        return BackgroundWorkResult.SUCCESS
                    }
                }
                PlanSyncOutcome.RetryLater -> {
                    store.markAttempt(failed = true, epoch = epoch)
                    return BackgroundWorkResult.RETRY
                }
                // Session handling signs the player out; unsynced plans stay (§6.5).
                PlanSyncOutcome.SignedOut -> return BackgroundWorkResult.SUCCESS
                PlanSyncOutcome.Rejected -> {
                    val planIds = pushed.filterNot { it.entry.deleted }.map { it.entry.id }
                    if (planIds.isEmpty()) {
                        store.markAttempt(failed = true, epoch = epoch)
                        return BackgroundWorkResult.RETRY
                    }
                    store.markInvalid(planIds)
                    onRejected(planIds.size)
                }
            }
        }
        return BackgroundWorkResult.RETRY
    }

    override suspend fun hasPendingWork(): Boolean = store.hasPendingWork()

    private companion object {
        /** The backend's caps: 20 entries and a 2 MiB body; half of it leaves headroom. */
        const val MAX_PUSH_ENTRIES = 20
        const val MAX_PUSH_BYTES = 1_048_576
    }
}

private fun reportRejectedBatch(planCount: Int) {
    CrashReporter.recordException(
        IllegalStateException("Electricity plan sync request refused with $planCount plans"),
    )
}
