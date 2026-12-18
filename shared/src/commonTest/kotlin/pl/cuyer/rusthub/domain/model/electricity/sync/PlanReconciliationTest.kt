package pl.cuyer.rusthub.domain.model.electricity.sync

import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.OVER_LIMIT
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.PENDING
import pl.cuyer.rusthub.domain.model.electricity.PlanSyncState.SYNCED
import kotlin.test.Test
import kotlin.test.assertEquals

class PlanReconciliationTest {
    private fun local(
        state: PlanSyncState,
        version: Long?,
        unacked: List<String> = emptyList(),
        hash: String = "local",
    ) = LocalPlanSnapshot(state, version, unacked, hash)

    private fun remote(version: Long, hash: String? = "remote", deleted: Boolean = false) =
        RemotePlanState(version, deleted, if (deleted) null else hash)

    @Test
    fun anEchoOfThisPhonesPushChangesNothing() {
        assertEquals(
            Reconciliation.Ignore,
            reconcile(local(SYNCED, 5), null, remote(5), fromConflict = false),
        )
        assertEquals(
            Reconciliation.Ignore,
            reconcile(local(PENDING, 5), null, remote(4), fromConflict = false),
        )
    }

    @Test
    fun aLostResponseIsRecognisedAsThisPhonesOwnWrite() {
        assertEquals(
            Reconciliation.OwnWrite(4, stillPending = false),
            reconcile(
                local(PENDING, null, listOf("h0", "h1"), hash = "h1"),
                null,
                remote(4, "h1"),
                fromConflict = false,
            ),
        )
    }

    @Test
    fun anEditAfterALostResponseStaysPending() {
        assertEquals(
            Reconciliation.OwnWrite(4, stillPending = true),
            reconcile(
                local(PENDING, null, listOf("h1"), hash = "h2"),
                null,
                remote(4, "h1"),
                fromConflict = true,
            ),
        )
    }

    @Test
    fun aSyncedPlanTakesTheServersVersion() {
        assertEquals(
            Reconciliation.TakeRemote,
            reconcile(local(SYNCED, 3), null, remote(5), fromConflict = false),
        )
        assertEquals(
            Reconciliation.TakeRemote,
            reconcile(local(SYNCED, 3), null, remote(5, deleted = true), fromConflict = false),
        )
    }

    @Test
    fun aPendingPlanThatChangedElsewhereIsAConflict() {
        assertEquals(
            Reconciliation.Conflict,
            reconcile(local(PENDING, 3), null, remote(5, "h9"), fromConflict = false),
        )
        assertEquals(
            Reconciliation.Conflict,
            reconcile(local(OVER_LIMIT, null), null, remote(1, "h9"), fromConflict = false),
        )
    }

    @Test
    fun aTombstoneForAPendingPlanIsAConflict() {
        assertEquals(
            Reconciliation.Conflict,
            reconcile(local(PENDING, 3), null, remote(5, deleted = true), fromConflict = false),
        )
    }

    @Test
    fun aConflictResultSkipsTheVersionCheck() {
        assertEquals(
            Reconciliation.Conflict,
            reconcile(local(PENDING, 5), null, remote(4, "h9"), fromConflict = true),
        )
    }

    @Test
    fun aDeleteThatLostToAnEditElsewhereRestoresTheEdit() {
        assertEquals(
            Reconciliation.RestoreRemote,
            reconcile(null, PendingDeleteSnapshot(3, emptyList()), remote(5), fromConflict = false),
        )
    }

    @Test
    fun aDeleteWhoseOwnCreateLandedIsRebased() {
        assertEquals(
            Reconciliation.RebaseDelete(2),
            reconcile(
                null,
                PendingDeleteSnapshot(null, listOf("h1")),
                remote(2, "h1"),
                fromConflict = true,
            ),
        )
    }

    @Test
    fun aDeleteAlreadyDoneOnTheServerIsDropped() {
        assertEquals(
            Reconciliation.DropDelete,
            reconcile(
                null,
                PendingDeleteSnapshot(3, emptyList()),
                remote(5, deleted = true),
                fromConflict = false,
            ),
        )
    }

    @Test
    fun anOlderChangeForAPendingDeleteChangesNothing() {
        assertEquals(
            Reconciliation.Ignore,
            reconcile(null, PendingDeleteSnapshot(5, emptyList()), remote(5), fromConflict = false),
        )
    }

    @Test
    fun anUnknownTombstoneIsIgnored() {
        assertEquals(
            Reconciliation.Ignore,
            reconcile(null, null, remote(5, deleted = true), fromConflict = false),
        )
        assertEquals(
            Reconciliation.TakeRemote,
            reconcile(null, null, remote(5), fromConflict = false),
        )
    }
}
