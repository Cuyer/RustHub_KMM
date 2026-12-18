package pl.cuyer.rusthub.domain.model.electricity.sync

/** One plan change sent to the server; [payload] is the plan JSON, null for a delete. */
data class PlanPushEntry(
    val id: String,
    /** The server version this change started from; null for a plan the server never had. */
    val baseVersion: Long?,
    val deleted: Boolean,
    val payload: String?,
)

enum class PlanPushStatus { APPLIED, CONFLICT, LIMIT, INVALID }

/** A plan as the server holds it; [payload] is compact JSON text, null for a tombstone. */
data class RemotePlan(
    val id: String,
    val version: Long,
    val deleted: Boolean,
    val payload: String?,
)

/**
 * The server's answer to one pushed change. [version] is set for APPLIED; [current] is the
 * server's state on a CONFLICT, or null when it holds no such plan ("push it again as new").
 */
data class PlanPushOutcome(
    val id: String,
    val status: PlanPushStatus,
    val version: Long?,
    val current: RemotePlan?,
    /** The server's words for an INVALID answer; never plan content. */
    val reason: String? = null,
)

/** One sync response: push results plus up to a page of changes above the sent cursor. */
data class PlanSyncPage(
    val results: List<PlanPushOutcome>,
    val changes: List<RemotePlan>,
    val cursor: Long,
    val hasMore: Boolean,
    val livePlans: Int,
    val limit: Int,
)

/** How one sync request ended. */
sealed interface PlanSyncOutcome {
    data class Page(val page: PlanSyncPage) : PlanSyncOutcome

    /** Offline, busy (409), throttled (429), not deployed yet (404) or failing: try later. */
    data object RetryLater : PlanSyncOutcome

    /** The account is gone (401 after the client's own token refresh). */
    data object SignedOut : PlanSyncOutcome

    /** The server refused the request itself (400, 413): retrying it unchanged cannot help. */
    data object Rejected : PlanSyncOutcome
}
