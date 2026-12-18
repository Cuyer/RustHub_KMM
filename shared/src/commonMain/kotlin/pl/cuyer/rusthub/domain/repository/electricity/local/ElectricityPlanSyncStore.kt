package pl.cuyer.rusthub.domain.repository.electricity.local

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushEntry
import pl.cuyer.rusthub.domain.model.electricity.sync.PlanPushOutcome
import pl.cuyer.rusthub.domain.model.electricity.sync.RemotePlan

/** Where plan sync stands on this phone; one per installation. */
data class PlanSyncCheckpoint(
    /** The account the stored plans were last synced with; null before the first sync. */
    val ownerId: String? = null,
    val cursor: Long = 0,
    /** When a pull last reached the end of the server's changes; 0 for never. */
    val lastPullAtMs: Long = 0,
    val lastAttemptFailed: Boolean = false,
    val planLimit: Int = DEFAULT_PLAN_LIMIT,
) {
    companion object {
        /** The backend's limit until a sync reports the account's own. */
        const val DEFAULT_PLAN_LIMIT = 100
    }
}

/** One taken push entry with the hash of the payload it sent; null for a delete. */
data class PushedPlan(val entry: PlanPushEntry, val hash: String?)

/**
 * The plans' sync bookkeeping, applying server answers to the stored plans in transactions
 * (docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md §6).
 *
 * A sync run works within one epoch, which [adoptAccount] returns. Switching accounts, signing
 * out and clearing start a new one; an answer passed with an older epoch then changes nothing,
 * so a run still in flight never writes after the account it worked for has gone. A null
 * epoch applies unconditionally.
 */
interface ElectricityPlanSyncStore {
    suspend fun checkpoint(): PlanSyncCheckpoint

    fun observeCheckpoint(): Flow<PlanSyncCheckpoint>

    /**
     * Binds the stored plans to [ownerId]. A different account than last time gets every
     * plan as new (uploaded into it) and starts from cursor 0; the same account changes nothing.
     */
    suspend fun adoptAccount(ownerId: String): Long

    /** The current epoch: a run whose epoch is older should stop. */
    fun syncEpoch(): Long

    /**
     * The next push: pending deletes first, then pending plans oldest change first, at most
     * [maxCount] entries and [maxBytes] of payload (at least one entry when any is waiting).
     * Records each taken payload's hash as unacknowledged.
     */
    suspend fun nextPush(maxCount: Int, maxBytes: Int): List<PushedPlan>

    suspend fun applyResults(
        pushed: List<PushedPlan>,
        results: List<PlanPushOutcome>,
        epoch: Long? = null,
    )

    suspend fun applyChanges(changes: List<RemotePlan>, epoch: Long? = null)

    suspend fun finishPage(
        cursor: Long,
        hasMore: Boolean,
        livePlans: Int,
        limit: Int,
        nowMs: Long,
        epoch: Long? = null,
    )

    suspend fun markAttempt(failed: Boolean, epoch: Long? = null)

    /** The server refused these plans as a whole request: hold them until the player edits. */
    suspend fun markInvalid(ids: List<String>)

    /** Any pending delete or pending plan. */
    suspend fun hasPendingWork(): Boolean

    /**
     * Signing out of the full account [leavingOwnerId]: the plans it holds on the server leave
     * the phone and the next pull starts over. Plans synced with another account (a guest the
     * player switched away from) stay, for the next account to adopt.
     */
    suspend fun dropSyncedPlans(leavingOwnerId: String)

    /** Account deletion: every plan, pending delete and the checkpoint go. */
    suspend fun clearAll()
}
