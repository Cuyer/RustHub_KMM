package pl.cuyer.rusthub.domain.model.electricity.sync

import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState

/** A stored plan as reconciliation sees it; hashes are [planHash] of canonical JSON. */
data class LocalPlanSnapshot(
    val syncState: PlanSyncState,
    val serverVersion: Long?,
    val unackedHashes: List<String>,
    val payloadHash: String,
)

/** A delete on this phone that the server has not confirmed yet. */
data class PendingDeleteSnapshot(
    val serverVersion: Long?,
    val unackedHashes: List<String>,
)

/** The server's state of one plan; [payloadHash] is null for a tombstone. */
data class RemotePlanState(
    val version: Long,
    val deleted: Boolean,
    val payloadHash: String?,
)

/** What one server answer does to the local plan with the same id. */
sealed interface Reconciliation {
    /** Nothing: an echo of this phone's own push, or a tombstone for a plan never here. */
    data object Ignore : Reconciliation

    /** The server's state replaces the local plan (a tombstone deletes it). */
    data object TakeRemote : Reconciliation

    /** The server holds a push whose answer was lost; [stillPending] when edited since. */
    data class OwnWrite(val version: Long, val stillPending: Boolean) : Reconciliation

    /** Both sides changed: the server's state takes the id, the local edit becomes a copy. */
    data object Conflict : Reconciliation

    /** An edit elsewhere beats a delete here: drop the pending delete, take the server's plan. */
    data object RestoreRemote : Reconciliation

    /** The plan the pending delete removes reached the server as [version]; delete that. */
    data class RebaseDelete(val version: Long) : Reconciliation

    /** The server already deleted the plan: the pending delete is done. */
    data object DropDelete : Reconciliation
}

/**
 * The rules of docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md §6.4 and
 * §6.6 for one server state [remote] of a plan stored here as [local] or deleted here as
 * [pendingDelete]. [fromConflict] is true for a push's CONFLICT result: that state is the
 * server's answer to this very push, so the version check that filters echoes is skipped.
 */
fun reconcile(
    local: LocalPlanSnapshot?,
    pendingDelete: PendingDeleteSnapshot?,
    remote: RemotePlanState,
    fromConflict: Boolean,
): Reconciliation {
    if (local != null) {
        val known = local.serverVersion
        return when {
            !fromConflict && known != null && remote.version <= known -> Reconciliation.Ignore
            !remote.deleted && remote.payloadHash in local.unackedHashes ->
                Reconciliation.OwnWrite(
                    version = remote.version,
                    stillPending = local.payloadHash != remote.payloadHash,
                )
            local.syncState == PlanSyncState.SYNCED -> Reconciliation.TakeRemote
            else -> Reconciliation.Conflict
        }
    }
    if (pendingDelete != null) {
        val known = pendingDelete.serverVersion
        return when {
            !fromConflict && known != null && remote.version <= known -> Reconciliation.Ignore
            remote.deleted -> Reconciliation.DropDelete
            remote.payloadHash in pendingDelete.unackedHashes ->
                Reconciliation.RebaseDelete(remote.version)
            else -> Reconciliation.RestoreRemote
        }
    }
    return if (remote.deleted) Reconciliation.Ignore else Reconciliation.TakeRemote
}
